"""
Facebook GraphQL Response Interceptor.
Instead of parsing the DOM, we intercept the network requests that
Facebook's frontend makes to its own GraphQL API. The JSON responses
contain structured listing data that is far more stable than DOM selectors.

How it works:
1. Register a response handler on the Playwright page
2. Navigate to Marketplace / Groups and scroll to trigger data loads
3. Facebook's React frontend fetches data via GraphQL
4. We capture those responses, parse the JSON, and extract listings
"""

from __future__ import annotations

import json
import logging
import re
from dataclasses import dataclass, field
from typing import Callable, Optional

from playwright.sync_api import Page, Response

from utils import extract_price, extract_fb_listing_id, clean_text, human_delay

logger = logging.getLogger(__name__)


@dataclass
class InterceptedListing:
    """Raw listing data extracted from a GraphQL response."""
    fb_id: str = ""
    title: str = ""
    price: int | None = None
    location: str = ""
    description: str = ""
    image_urls: list[str] = field(default_factory=list)
    listing_url: str = ""
    poster_name: str = ""
    poster_profile_url: str = ""
    poster_id: str = ""
    posted_at: str = ""
    source_type: str = ""
    source_name: str = ""

    def to_db_dict(self) -> dict:
        return {
            "fb_listing_id": self.fb_id,
            "title": self.title,
            "price": self.price,
            "location": self.location,
            "description": self.description,
            "image_urls": self.image_urls,
            "listing_url": self.listing_url,
            "poster_name": self.poster_name,
            "poster_profile_url": self.poster_profile_url,
            "posted_at": self.posted_at,
            "source_type": self.source_type,
            "source_name": self.source_name,
        }


class GraphQLInterceptor:
    """
    Captures and parses Facebook GraphQL responses.

    Usage:
        interceptor = GraphQLInterceptor()
        interceptor.attach(page)
        # ... navigate and scroll ...
        listings = interceptor.get_listings()
        interceptor.detach(page)
    """

    # Known GraphQL doc_ids / query names related to Marketplace and Groups
    # These are the operation names Facebook uses internally.
    # They may change over time but are much more stable than DOM classes.
    MARKETPLACE_PATTERNS = [
        "MarketplaceFeed",
        "MarketplaceSearch",
        "MarketplaceCategory",
        "CometMarketplace",
        "MarketplaceRental",
        "MarketplacePropertyRentals",
        "MarketplaceListings",
        "marketplace_search",
        "marketplace_feed",
    ]

    GROUP_PATTERNS = [
        "GroupsCometFeed",
        "CometGroupFeed",
        "GroupFeed",
        "GroupPosts",
        "GroupsCometFeedQuery",
    ]

    GRAPHQL_URL_PATTERNS = [
        "facebook.com/api/graphql",
        "facebook.com/graphql",
    ]

    def __init__(self):
        self._listings: list[InterceptedListing] = []
        self._seen_ids: set[str] = set()
        self._source_type: str = "marketplace"
        self._source_name: str = "Marketplace"
        self._handler: Callable | None = None
        self._raw_responses: list[dict] = []  # for debugging

    def set_source(self, source_type: str, source_name: str):
        """Set the current source context (marketplace vs group name)."""
        self._source_type = source_type
        self._source_name = source_name

    def attach(self, page: Page):
        """Start intercepting GraphQL responses on this page."""
        self._handler = lambda response: self._on_response(response)
        page.on("response", self._handler)
        logger.debug("GraphQL interceptor attached")

    def detach(self, page: Page):
        """Stop intercepting."""
        if self._handler:
            page.remove_listener("response", self._handler)
            self._handler = None
        logger.debug("GraphQL interceptor detached")

    def get_listings(self) -> list[InterceptedListing]:
        """Return all intercepted listings so far."""
        return list(self._listings)

    def get_raw_responses(self) -> list[dict]:
        """Return raw JSON responses for debugging."""
        return self._raw_responses

    def clear(self):
        """Reset for a new scrape target."""
        self._listings.clear()
        self._seen_ids.clear()
        self._raw_responses.clear()

    def _on_response(self, response: Response):
        """Callback for every network response."""
        try:
            url = response.url

            # Only process GraphQL endpoints
            if not any(pattern in url for pattern in self.GRAPHQL_URL_PATTERNS):
                return

            # Only process successful responses
            if response.status != 200:
                return

            content_type = response.headers.get("content-type", "")
            if "json" not in content_type and "text" not in content_type:
                return

            body = response.text()
            self._parse_graphql_response(body)

        except Exception as e:
            # Don't crash the browser on parse errors
            logger.debug(f"Response handler error: {e}")

    def _parse_graphql_response(self, body: str):
        """
        Parse a GraphQL response body.
        Facebook often returns multiple JSON objects separated by newlines,
        or a single JSON object. Handle both.
        """
        # Facebook sometimes sends multiple JSON payloads separated by newlines
        json_objects = []

        # Try parsing as a single JSON object first
        try:
            data = json.loads(body)
            json_objects.append(data)
        except json.JSONDecodeError:
            # Try splitting by newlines (batched responses)
            for line in body.strip().split("\n"):
                line = line.strip()
                if line.startswith("{"):
                    try:
                        data = json.loads(line)
                        json_objects.append(data)
                    except json.JSONDecodeError:
                        continue

        for data in json_objects:
            self._raw_responses.append(data)
            self._extract_from_payload(data)

    def _extract_from_payload(self, data: dict, depth: int = 0):
        """
        Recursively walk the GraphQL JSON response looking for listing nodes.
        Facebook's response structure varies, but listing objects typically have
        recognizable field patterns.
        """
        if depth > 15:  # prevent infinite recursion
            return

        if isinstance(data, dict):
            # ── Check if this node is a Marketplace listing ──
            if self._is_marketplace_listing(data):
                listing = self._parse_marketplace_node(data)
                if listing and listing.fb_id not in self._seen_ids:
                    self._seen_ids.add(listing.fb_id)
                    self._listings.append(listing)
                    return

            # ── Check if this node is a Group post ──
            if self._is_group_post(data):
                listing = self._parse_group_post_node(data)
                if listing and listing.fb_id not in self._seen_ids:
                    self._seen_ids.add(listing.fb_id)
                    self._listings.append(listing)
                    return

            # Recurse into dict values
            for value in data.values():
                self._extract_from_payload(value, depth + 1)

        elif isinstance(data, list):
            for item in data:
                self._extract_from_payload(item, depth + 1)

    def _is_marketplace_listing(self, node: dict) -> bool:
        """Heuristic: does this JSON node look like a Marketplace listing?"""
        # Marketplace listings typically have these fields
        indicators = [
            # Common field patterns in Marketplace GraphQL responses
            "listing_id" in node,
            "marketplace_listing_title" in node,
            "listing_price" in node,
            "__typename" in node and "Listing" in str(node.get("__typename", "")),
            "primary_listing_photo" in node,
            "location" in node and "listing" in str(node.get("__typename", "")).lower(),
            # Price amount pattern
            "amount" in node and "currency" in node,
        ]

        # Also check for nested patterns
        if "node" in node and isinstance(node["node"], dict):
            inner = node["node"]
            indicators.extend([
                "listing_id" in inner,
                "marketplace_listing_title" in inner,
                "__typename" in inner and "Listing" in str(inner.get("__typename", "")),
            ])

        return sum(indicators) >= 2

    def _is_group_post(self, node: dict) -> bool:
        """Heuristic: does this JSON node look like a Group post?"""
        indicators = [
            "__typename" in node and node.get("__typename") in ("Story", "GroupPost", "Post"),
            "message" in node and "created_time" in node,
            "comet_sections" in node,
            "group" in node and "message" in node,
        ]
        return sum(indicators) >= 2

    def _parse_marketplace_node(self, node: dict) -> InterceptedListing | None:
        """Extract listing data from a Marketplace GraphQL node."""

        # The listing data might be in node directly or under node["node"]
        data = node.get("node", node)

        listing = InterceptedListing(
            source_type=self._source_type,
            source_name=self._source_name,
        )

        # ── ID ──
        listing.fb_id = str(
            data.get("listing_id")
            or data.get("id")
            or data.get("tracking", {}).get("listing_id", "")
        )
        if not listing.fb_id:
            return None
        listing.fb_id = f"mp_{listing.fb_id}"

        # ── Title ──
        listing.title = (
            data.get("marketplace_listing_title")
            or data.get("name")
            or _deep_get(data, "marketplace_listing_title")
            or ""
        )

        # ── Price ──
        price_data = (
            data.get("listing_price")
            or data.get("price")
            or {}
        )
        if isinstance(price_data, dict):
            amount = price_data.get("amount") or price_data.get("amount_with_offset_in_currency")
            if amount:
                try:
                    # Facebook sometimes returns amount in cents
                    amt = float(amount)
                    listing.price = int(amt) if amt > 100 else int(amt * 100)
                except (ValueError, TypeError):
                    pass
            # Also try formatted string
            formatted = price_data.get("formatted_amount") or price_data.get("text", "")
            if not listing.price and formatted:
                listing.price = extract_price(formatted)
        elif isinstance(price_data, str):
            listing.price = extract_price(price_data)

        # ── Location ──
        location_data = data.get("location") or data.get("location_text") or {}
        if isinstance(location_data, dict):
            listing.location = (
                location_data.get("reverse_geocode", {}).get("city_page", {}).get("name")
                or location_data.get("city")
                or location_data.get("name")
                or ""
            )
        elif isinstance(location_data, str):
            listing.location = location_data

        # ── Description ──
        description = data.get("redacted_description") or data.get("description") or {}
        if isinstance(description, dict):
            listing.description = description.get("text", "")
        elif isinstance(description, str):
            listing.description = description

        # ── Images ──
        photo = data.get("primary_listing_photo") or data.get("photo") or {}
        if isinstance(photo, dict):
            img_url = (
                photo.get("image", {}).get("uri")
                or photo.get("uri")
                or photo.get("url")
            )
            if img_url:
                listing.image_urls.append(img_url)

        # Additional photos
        photos = data.get("listing_photos") or data.get("photos") or []
        if isinstance(photos, list):
            for p in photos[:5]:
                if isinstance(p, dict):
                    uri = (
                        p.get("image", {}).get("uri")
                        or p.get("uri")
                        or p.get("url")
                    )
                    if uri and uri not in listing.image_urls:
                        listing.image_urls.append(uri)

        # ── Poster info ──
        seller = (
            data.get("marketplace_listing_seller")
            or data.get("seller")
            or data.get("actor")
            or {}
        )
        if isinstance(seller, dict):
            listing.poster_name = seller.get("name", "")
            poster_id = seller.get("id", "")
            if poster_id:
                listing.poster_id = str(poster_id)
                listing.poster_profile_url = f"https://www.facebook.com/profile.php?id={poster_id}"
            url = seller.get("url") or seller.get("uri", "")
            if url and not listing.poster_profile_url:
                listing.poster_profile_url = url

        # ── Listing URL ──
        listing.listing_url = (
            data.get("story_url")
            or data.get("url")
            or f"https://www.facebook.com/marketplace/item/{listing.fb_id.replace('mp_', '')}"
        )

        # ── Timestamp ──
        listing.posted_at = str(data.get("creation_time") or data.get("created_time") or "")

        return listing

    def _parse_group_post_node(self, node: dict) -> InterceptedListing | None:
        """Extract listing data from a Group post GraphQL node."""

        data = node.get("node", node)

        listing = InterceptedListing(
            source_type=self._source_type,
            source_name=self._source_name,
        )

        # ── ID ──
        post_id = str(data.get("post_id") or data.get("id") or "")
        if not post_id:
            return None
        listing.fb_id = f"gp_{post_id}"

        # ── Message / Description ──
        message = data.get("message") or data.get("text") or {}
        if isinstance(message, dict):
            listing.description = message.get("text", "")
        elif isinstance(message, str):
            listing.description = message

        # Also check comet_sections for rendered text
        comet = data.get("comet_sections", {})
        if isinstance(comet, dict):
            content = comet.get("content", {})
            story = content.get("story", {})
            msg = story.get("message") or story.get("text") or {}
            if isinstance(msg, dict) and msg.get("text"):
                listing.description = msg["text"]

        if not listing.description:
            return None

        # ── Title (first line of post) ──
        lines = listing.description.split("\n")
        listing.title = clean_text(lines[0][:100]) if lines else ""

        # ── Price ──
        listing.price = extract_price(listing.description)

        # ── Poster ──
        actors = data.get("actors") or []
        actor = actors[0] if actors else data.get("actor") or {}
        if isinstance(actor, dict):
            listing.poster_name = actor.get("name", "")
            poster_id = actor.get("id", "")
            if poster_id:
                listing.poster_id = str(poster_id)
                listing.poster_profile_url = f"https://www.facebook.com/profile.php?id={poster_id}"
            url = actor.get("url") or actor.get("uri", "")
            if url and not listing.poster_profile_url:
                listing.poster_profile_url = url

        # ── Images ──
        attachments = data.get("attachments") or []
        for att in attachments:
            if not isinstance(att, dict):
                continue

            # Primary image: styles → attachment → media → photo_image → uri
            styles_att = att.get("styles", {}).get("attachment", {})
            primary_media = styles_att.get("media", {})
            if isinstance(primary_media, dict):
                uri = (
                    primary_media.get("photo_image", {}).get("uri")
                    or primary_media.get("image", {}).get("uri")
                    or primary_media.get("uri")
                )
                if uri and uri not in listing.image_urls:
                    listing.image_urls.append(uri)

            # Additional images in subattachments
            subnodes = styles_att.get("all_subattachments", {}).get("nodes", [])
            for sub in subnodes[:9]:
                if not isinstance(sub, dict):
                    continue
                sub_media = sub.get("media", {})
                if isinstance(sub_media, dict):
                    uri = (
                        sub_media.get("photo_image", {}).get("uri")
                        or sub_media.get("image", {}).get("uri")
                        or sub_media.get("uri")
                    )
                    if uri and uri not in listing.image_urls:
                        listing.image_urls.append(uri)

            # Fallback: direct media on the attachment (older format)
            direct_media = att.get("media") or att.get("photo") or {}
            if isinstance(direct_media, dict):
                uri = (
                    direct_media.get("photo_image", {}).get("uri")
                    or direct_media.get("image", {}).get("uri")
                    or direct_media.get("uri")
                )
                if uri and uri not in listing.image_urls:
                    listing.image_urls.append(uri)

        # ── Timestamp ──
        listing.posted_at = str(data.get("created_time") or data.get("creation_time") or "")

        # ── Post URL ──
        listing.listing_url = (
            data.get("url")
            or data.get("permalink_url")
            or ""
        )

        return listing


def _deep_get(data: dict, key: str, depth: int = 0) -> str | None:
    """Recursively search for a key in nested dicts."""
    if depth > 8:
        return None
    if key in data:
        val = data[key]
        return val if isinstance(val, str) else None
    for v in data.values():
        if isinstance(v, dict):
            result = _deep_get(v, key, depth + 1)
            if result:
                return result
    return None
