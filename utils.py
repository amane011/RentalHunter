"""
Utility functions for the scraper.
Human-like delays, text parsing, price extraction.
"""

from __future__ import annotations

import random
import time
import re
import logging

logger = logging.getLogger(__name__)


def human_delay(mean: float = 3.5, std: float = 1.2, minimum: float = 1.5, maximum: float = 6.0):
    """Sleep for a human-like random duration using gaussian distribution."""
    delay = max(minimum, min(maximum, random.gauss(mean, std)))
    logger.debug(f"Sleeping {delay:.1f}s")
    time.sleep(delay)


def short_delay():
    """Brief pause between rapid actions (0.5-1.5s)."""
    time.sleep(random.uniform(0.5, 1.5))


def extract_price(text: str) -> int | None:
    """
    Extract monthly rent price from listing text.
    Returns price in dollars or None if not found.
    """
    if not text:
        return None

    text = text.lower().replace(",", "")

    # Common patterns: "$2200", "$2,200/month", "$2200/mo", "2200/month"
    patterns = [
        r'\$\s*(\d{3,5})\s*(?:/\s*(?:mo|month|mth))?',
        r'(\d{3,5})\s*(?:/\s*(?:mo|month|mth))',
        r'rent[:\s]+\$?\s*(\d{3,5})',
        r'(\d{3,5})\s*(?:per|a)\s*month',
    ]

    for pattern in patterns:
        match = re.search(pattern, text)
        if match:
            price = int(match.group(1))
            # Sanity check: monthly rent should be between $400 and $15000
            if 400 <= price <= 15000:
                return price

    return None


def extract_bedrooms(text: str) -> int | None:
    """Extract bedroom count from listing text."""
    if not text:
        return None

    text = text.lower()
    patterns = [
        r'(\d)\s*(?:br|bed|bedroom|bd)',
        r'(\d)\s*-?\s*bed',
        r'(studio)',
    ]

    for pattern in patterns:
        match = re.search(pattern, text)
        if match:
            val = match.group(1)
            if val == "studio":
                return 0
            return int(val)

    return None


def extract_fb_listing_id(url: str) -> str | None:
    """Extract a unique listing identifier from a Facebook URL."""
    if not url:
        return None

    # Marketplace: /marketplace/item/123456789/
    match = re.search(r'/marketplace/item/(\d+)', url)
    if match:
        return f"mp_{match.group(1)}"

    # Group post: /groups/123/posts/456 or permalink/456
    match = re.search(r'/(?:posts|permalink)/(\d+)', url)
    if match:
        return f"gp_{match.group(1)}"

    # Fallback: use last numeric segment
    match = re.search(r'/(\d{8,})', url)
    if match:
        return f"fb_{match.group(1)}"

    return None


def clean_text(text: str) -> str:
    """Clean up scraped text - normalize whitespace, remove junk."""
    if not text:
        return ""
    # Normalize whitespace
    text = re.sub(r'\s+', ' ', text).strip()
    # Remove "See more" artifacts
    text = re.sub(r'\s*See more\s*$', '', text, flags=re.IGNORECASE)
    return text


def extract_join_year(text: str) -> int | None:
    """Extract Facebook join year from profile 'Joined' text."""
    if not text:
        return None

    match = re.search(r'(?:joined|member since).*?(\d{4})', text.lower())
    if match:
        year = int(match.group(1))
        if 2004 <= year <= 2026:
            return year

    return None
