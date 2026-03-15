#!/usr/bin/env python3
"""
Rental Hunter - Facebook Scraper
=================================
Main entry point. Orchestrates:
1. Launch browser with persistent Facebook session
2. Scrape Marketplace rental listings
3. Scrape configured Facebook groups
4. Validate new poster profiles
5. Store everything in SQLite

Usage:
    python scrape.py                  # full scrape
    python scrape.py --marketplace    # marketplace only
    python scrape.py --groups         # groups only
    python scrape.py --validate       # validate only (no new scraping)
    python scrape.py --login          # just login and save session

Schedule with cron:
    */90 * * * * cd ~/rental-hunter/scraper && python scrape.py >> logs/scrape.log 2>&1
"""

import argparse
import logging
import sys
import os
from datetime import datetime
from pathlib import Path

import yaml
from playwright.sync_api import sync_playwright

from db import Database
from graphql_interceptor import GraphQLInterceptor
from marketplace import scrape_marketplace
from groups import scrape_groups
from profile import validate_listings_batch

# ── Configuration ─────────────────────────────────────────────

CONFIG_PATH = os.path.join(os.path.dirname(__file__), "config.yaml")
SESSION_DIR = os.path.join(os.path.dirname(__file__), ".browser_session")


def load_config() -> dict:
    with open(CONFIG_PATH, "r") as f:
        return yaml.safe_load(f)


def setup_logging(config: dict):
    log_cfg = config.get("logging", {})
    log_level = getattr(logging, log_cfg.get("level", "INFO").upper())
    log_file = log_cfg.get("file", "logs/scrape.log")

    os.makedirs(os.path.dirname(log_file), exist_ok=True)

    logging.basicConfig(
        level=log_level,
        format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
        handlers=[
            logging.StreamHandler(sys.stdout),
            logging.FileHandler(log_file),
        ]
    )


logger = logging.getLogger(__name__)


# ── Browser / Login ───────────────────────────────────────────

def launch_browser(playwright):
    """
    Launch Chromium with a persistent context.
    The session directory stores cookies/auth so you don't re-login every run.
    """
    os.makedirs(SESSION_DIR, exist_ok=True)

    context = playwright.chromium.launch_persistent_context(
        user_data_dir=SESSION_DIR,
        headless=False,     # Set to True once you've confirmed login works
        viewport={"width": 1280, "height": 900},
        locale="en-US",
        timezone_id="America/New_York",
        # Slow things down slightly to appear more human
        slow_mo=100,
        args=[
            "--disable-blink-features=AutomationControlled",
        ]
    )

    return context


def ensure_logged_in(page) -> bool:
    """
    Check if we're logged into Facebook.
    If not, navigate to login page and wait for user to log in manually.
    """
    logger.info("Checking Facebook login status...")

    page.goto("https://www.facebook.com/", wait_until="domcontentloaded", timeout=30000)
    page.wait_for_timeout(3000)

    # Check if we're on a logged-in page
    # Logged in: URL stays facebook.com, page has navigation elements
    # Not logged in: redirected to login page or see login form
    if "login" in page.url.lower() or page.query_selector('input[name="email"]'):
        logger.warning("Not logged into Facebook!")
        logger.info("=" * 60)
        logger.info("  Please log in to Facebook in the browser window.")
        logger.info("  The script will continue once you're logged in.")
        logger.info("  Your session will be saved for future runs.")
        logger.info("=" * 60)

        # Wait for the user to complete login (check every 5 seconds, max 5 minutes)
        for _ in range(60):
            page.wait_for_timeout(5000)
            if "login" not in page.url.lower() and not page.query_selector('input[name="email"]'):
                logger.info("Login successful! Session saved.")
                return True

        logger.error("Login timeout. Please run `python scrape.py --login` and log in manually.")
        return False

    logger.info("Already logged into Facebook.")
    return True


# ── Main Orchestration ────────────────────────────────────────

def run_scrape(args):
    config = load_config()
    setup_logging(config)

    db = Database(config["database"]["path"])

    logger.info("=" * 60)
    logger.info(f"  Rental Hunter - Scrape Run @ {datetime.now().isoformat()}")
    logger.info("=" * 60)

    run_id = db.start_scrape_run()
    total_found = 0
    total_new = 0
    status = "success"

    with sync_playwright() as pw:
        context = launch_browser(pw)
        page = context.pages[0] if context.pages else context.new_page()

        try:
            if not ensure_logged_in(page):
                db.finish_scrape_run(run_id, 0, 0, "failed_login")
                context.close()
                return

            # ── Login only mode ──
            if args.login:
                logger.info("Login mode: session saved. Exiting.")
                context.close()
                return

            # Create shared GraphQL interceptor and attach to page
            interceptor = GraphQLInterceptor()
            interceptor.attach(page)

            # ── Scrape Marketplace ──
            if not args.groups and not args.validate:
                try:
                    mp_listings = scrape_marketplace(page, config, interceptor)
                    for listing in mp_listings:
                        lid, is_new = db.insert_listing(listing)
                        total_found += 1
                        if is_new:
                            total_new += 1
                    logger.info(f"Marketplace: {len(mp_listings)} found, {total_new} new")
                except Exception as e:
                    logger.error(f"Marketplace scraping failed: {e}", exc_info=True)
                    status = "partial"

            # ── Scrape Groups ──
            if not args.marketplace and not args.validate:
                try:
                    # Sync groups from config to DB
                    for group in config.get("groups", []):
                        db.upsert_group(group["name"], group["url"])

                    group_listings = scrape_groups(page, config, interceptor)
                    new_from_groups = 0
                    for listing in group_listings:
                        lid, is_new = db.insert_listing(listing)
                        total_found += 1
                        if is_new:
                            total_new += 1
                            new_from_groups += 1
                    logger.info(f"Groups: {len(group_listings)} found, {new_from_groups} new")
                except Exception as e:
                    logger.error(f"Group scraping failed: {e}", exc_info=True)
                    status = "partial"

            # ── Validate Profiles ──
            if not args.marketplace and not args.groups:
                if config.get("scraping", {}).get("validate_profiles", True):
                    try:
                        unvalidated = db.get_unvalidated_listings(
                            limit=config.get("scraping", {}).get("max_profile_validations_per_run", 20)
                        )
                        if unvalidated:
                            logger.info(f"Validating {len(unvalidated)} profiles...")
                            results = validate_listings_batch(page, unvalidated, config)
                            for result in results:
                                db.update_validation(result["listing_id"], result)
                            logger.info(f"Validated {len(results)} profiles")
                        else:
                            logger.info("No profiles to validate")
                    except Exception as e:
                        logger.error(f"Profile validation failed: {e}", exc_info=True)
                        # Don't mark as partial for validation failures

            # Detach interceptor
            interceptor.detach(page)

            # ── Save raw responses for debugging (optional) ──
            if args.debug_responses:
                _save_debug_responses(interceptor)

        except Exception as e:
            logger.error(f"Scrape run failed: {e}", exc_info=True)
            status = "failed"

        finally:
            context.close()

    db.finish_scrape_run(run_id, total_found, total_new, status)

    # ── Summary ──
    stats = db.get_stats()
    logger.info("─" * 40)
    logger.info(f"  Run complete: {total_found} found, {total_new} new")
    logger.info(f"  Database total: {stats['total_listings']} listings")
    logger.info(f"  New today: {stats['new_today']}")
    logger.info("─" * 40)


# ── CLI ───────────────────────────────────────────────────────

def main():
    parser = argparse.ArgumentParser(description="Rental Hunter - Facebook Scraper")
    parser.add_argument("--marketplace", action="store_true", help="Scrape Marketplace only")
    parser.add_argument("--groups", action="store_true", help="Scrape groups only")
    parser.add_argument("--validate", action="store_true", help="Validate profiles only (no scraping)")
    parser.add_argument("--login", action="store_true", help="Just login and save session")
    parser.add_argument("--debug-responses", action="store_true", help="Save raw GraphQL responses for debugging")
    args = parser.parse_args()

    run_scrape(args)


def _save_debug_responses(interceptor: GraphQLInterceptor):
    """Save raw GraphQL responses to a JSON file for inspection."""
    import json
    debug_dir = os.path.join(os.path.dirname(__file__), "logs")
    os.makedirs(debug_dir, exist_ok=True)
    debug_path = os.path.join(debug_dir, f"graphql_responses_{datetime.now().strftime('%Y%m%d_%H%M%S')}.json")
    raw = interceptor.get_raw_responses()
    with open(debug_path, "w") as f:
        json.dump(raw, f, indent=2, default=str)
    logger.info(f"Saved {len(raw)} raw GraphQL responses to {debug_path}")


if __name__ == "__main__":
    main()
