# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Rental Hunter is a Facebook scraper for finding rental listings from Marketplace and Facebook Groups. It uses Playwright to automate browser interactions and intercepts Facebook's GraphQL API responses to extract listing data (more resilient than DOM parsing).

## Commands

```bash
# Setup (run once)
./setup.sh

# Activate virtual environment
source .venv/bin/activate

# First-time login (saves browser session)
python scrape.py --login

# Full scrape (Marketplace + Groups + validation)
python scrape.py

# Scrape specific sources
python scrape.py --marketplace    # Marketplace only
python scrape.py --groups         # Groups only
python scrape.py --validate       # Profile validation only

# Debug mode (saves raw GraphQL responses)
python scrape.py --debug-responses
```

## Architecture

**Data Flow:**
1. `scrape.py` orchestrates the run: launches Playwright browser with persistent session
2. `GraphQLInterceptor` attaches to page and captures Facebook's internal GraphQL responses
3. `marketplace.py` and `groups.py` navigate and scroll to trigger data loads
4. `profile.py` validates poster profiles for scam detection (photo, account age, friends visibility)
5. `db.py` stores listings in SQLite with deduplication by `fb_listing_id`

**Key Design Decisions:**
- GraphQL interception vs DOM parsing: Facebook's GraphQL schema is more stable than CSS classes
- Persistent browser context in `.browser_session/` preserves login across runs
- Listings are prefixed with source type: `mp_` (Marketplace) or `gp_` (Group post)
- Human-like delays via gaussian distribution to avoid detection

**Configuration:** All settings in `config.yaml`:
- `groups`: Facebook group URLs to scrape
- `location`: City/state for Marketplace filtering
- `scraping`: Scroll counts, delays, validation limits
- `validation`: Scoring weights for profile trust assessment

## File Structure

- `scrape.py` - CLI entry point and orchestration
- `graphql_interceptor.py` - Captures/parses Facebook GraphQL responses
- `marketplace.py` - Marketplace navigation and scrolling
- `groups.py` - Group scraping with rental keyword filtering
- `profile.py` - Poster profile validation logic
- `db.py` - SQLite schema and CRUD operations
- `utils.py` - Price extraction, text cleaning, delays

## Note on Imports

The code imports from `facebook.graphql_interceptor`, `facebook.marketplace`, etc., but files are in the root directory. This requires either:
- A `facebook/` package directory with `__init__.py`
- Or modifying imports to be direct (e.g., `from graphql_interceptor import ...`)
