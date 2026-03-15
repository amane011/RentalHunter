"""
Facebook Groups scraper (GraphQL approach).
Instead of parsing DOM elements, we intercept GraphQL responses
as the user scrolls through group feeds. Much more resilient to
Facebook's frequent DOM changes.

Rental post filtering still happens via keyword matching on the
extracted text content.
"""

from __future__ import annotations

import logging
from playwright.sync_api import Page

from graphql_interceptor import GraphQLInterceptor
from utils import human_delay

logger = logging.getLogger(__name__)

# Keywords that suggest a post is a rental listing
RENTAL_KEYWORDS = [
    "rent", "lease", "sublet", "sublease", "apartment", "apt",
    "bedroom", "br", "bed", "bath", "room", "studio",
    "avail", "move-in", "move in", "tenant", "landlord",
    "utilities", "heat", "water", "laundry", "parking",
    "/mo", "/month", "per month", "deposit",
]

STRONG_SIGNALS = [
    "for rent", "available for lease", "sublet", "sublease",
    "looking for tenant", "room for rent", "apartment for rent",
]


def scrape_groups(page: Page, config: dict, interceptor: GraphQLInterceptor) -> list[dict]:
    """
    Scrape rental listings from all configured Facebook groups
    via GraphQL interception.

    Args:
        page: Playwright page (already logged in)
        config: Parsed config.yaml
        interceptor: GraphQL interceptor instance

    Returns:
        List of listing dicts ready for DB insertion
    """
    all_listings = []
    groups = config.get("groups", [])
    scrape_cfg = config["scraping"]

    if not groups:
        logger.warning("No groups configured in config.yaml")
        return []

    for group in groups:
        group_name = group["name"]
        group_url = group["url"]

        logger.info(f"Scraping group: {group_name}")

        try:
            group_listings = _scrape_single_group(
                page, group_url, group_name, scrape_cfg, interceptor
            )
            all_listings.extend(group_listings)
            logger.info(f"  → {len(group_listings)} rental listings from {group_name}")
        except Exception as e:
            logger.error(f"Failed to scrape group {group_name}: {e}")
            continue

        # Delay between groups
        human_delay(mean=5.0, std=2.0, minimum=3.0, maximum=8.0)

    logger.info(f"Total: {len(all_listings)} rental listings from {len(groups)} groups")
    return all_listings


def _scrape_single_group(
    page: Page,
    group_url: str,
    group_name: str,
    scrape_cfg: dict,
    interceptor: GraphQLInterceptor
) -> list[dict]:
    """Scrape a single Facebook group for rental listings."""

    # Reset interceptor for this group
    interceptor.clear()
    interceptor.set_source("group", group_name)

    page.goto(group_url, wait_until="domcontentloaded", timeout=30000)
    human_delay()

    max_scrolls = scrape_cfg.get("max_scrolls_per_group", 5)

    for i in range(max_scrolls):
        page.evaluate("window.scrollBy(0, window.innerHeight * 1.5)")
        human_delay(
            mean=scrape_cfg.get("scroll_delay_mean", 3.5),
            std=scrape_cfg.get("scroll_delay_std", 1.2),
        )

        current_count = len(interceptor.get_listings())
        logger.debug(f"  Scroll {i+1}/{max_scrolls}: {current_count} posts captured")

    # Get all captured posts and filter for rental listings
    all_posts = interceptor.get_listings()
    rental_listings = []

    for post in all_posts:
        db_dict = post.to_db_dict()
        description = db_dict.get("description", "")
        if _is_rental_post(description):
            rental_listings.append(db_dict)

    logger.debug(f"  Filtered {len(all_posts)} posts → {len(rental_listings)} rental listings")
    return rental_listings


def _is_rental_post(text: str) -> bool:
    """
    Heuristic: determine if a group post is about a rental listing.
    Requires at least 2 rental-related keywords or 1 strong signal.
    """
    if not text or len(text) < 20:
        return False

    text_lower = text.lower()

    # Strong signals (any one is enough)
    if any(signal in text_lower for signal in STRONG_SIGNALS):
        return True

    # Weak signals (need at least 2, or 1 + price)
    keyword_count = sum(1 for kw in RENTAL_KEYWORDS if kw in text_lower)
    has_price = "$" in text or any(p in text_lower for p in ["/mo", "/month", "per month"])

    if has_price and keyword_count >= 1:
        return True
    if keyword_count >= 2:
        return True

    return False
