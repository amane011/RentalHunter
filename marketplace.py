"""
Facebook Marketplace scraper (GraphQL approach).
Instead of parsing DOM elements, we:
1. Attach a GraphQL interceptor
2. Navigate to Marketplace and scroll to trigger data loads
3. Facebook's frontend fetches listing data via GraphQL
4. We capture those structured JSON responses

This is far more resilient to DOM changes since the GraphQL
schema changes much less frequently than CSS classes.
"""

from __future__ import annotations

import logging
from playwright.sync_api import Page

from graphql_interceptor import GraphQLInterceptor
from utils import human_delay

logger = logging.getLogger(__name__)


def scrape_marketplace(page: Page, config: dict, interceptor: GraphQLInterceptor) -> list[dict]:
    """
    Scrape Facebook Marketplace rental listings via GraphQL interception.

    Args:
        page: Playwright page (already logged in)
        config: Parsed config.yaml
        interceptor: GraphQL interceptor instance

    Returns:
        List of listing dicts ready for DB insertion
    """
    location = config["location"]
    scrape_cfg = config["scraping"]

    interceptor.clear()
    interceptor.set_source("marketplace", "Marketplace")

    logger.info(f"Navigating to Marketplace ({location['city']}, {location['state']})...")

    # Navigate to Marketplace property rentals
    marketplace_url = (
        f"https://www.facebook.com/marketplace/{location['city'].lower()}"
        f"-{location['state'].lower()}/propertyrentals"
    )

    page.goto(marketplace_url, wait_until="domcontentloaded", timeout=30000)
    human_delay(mean=3.0, std=1.0, minimum=2.0, maximum=5.0)

    # Fallback: if we didn't land on marketplace, try the generic URL
    if "marketplace" not in page.url.lower():
        logger.warning("Direct marketplace URL failed, trying generic...")
        page.goto(
            "https://www.facebook.com/marketplace/category/propertyrentals",
            wait_until="domcontentloaded",
            timeout=30000
        )
        human_delay()

    # Scroll to trigger GraphQL data loads
    max_scrolls = scrape_cfg.get("max_scrolls_marketplace", 8)
    logger.info(f"Scrolling Marketplace ({max_scrolls} scrolls) to trigger data loads...")

    for i in range(max_scrolls):
        page.evaluate("window.scrollBy(0, window.innerHeight * 1.5)")
        human_delay(
            mean=scrape_cfg.get("scroll_delay_mean", 3.5),
            std=scrape_cfg.get("scroll_delay_std", 1.2),
        )

        current_count = len(interceptor.get_listings())
        logger.debug(f"  Scroll {i+1}/{max_scrolls}: {current_count} listings captured")

    # Collect results
    listings = interceptor.get_listings()
    logger.info(f"Captured {len(listings)} Marketplace listings via GraphQL")

    return [listing.to_db_dict() for listing in listings]
