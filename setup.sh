#!/bin/bash
# ============================================================
# Rental Hunter - Setup Script
# ============================================================
# Run this once to set up the scraper on your Mac.

set -e

echo "🏠 Rental Hunter - Setup"
echo "========================"

# Check Python
if ! command -v python3 &> /dev/null; then
    echo "❌ Python 3 not found. Install with: brew install python3"
    exit 1
fi
echo "✅ Python 3 found: $(python3 --version)"

# Create virtual environment
echo ""
echo "📦 Creating virtual environment..."
python3 -m venv .venv
source .venv/bin/activate

# Install dependencies
echo "📦 Installing dependencies..."
pip install -r requirements.txt

# Install Playwright browsers
echo "🌐 Installing Chromium for Playwright..."
playwright install chromium

# Create directories
mkdir -p logs
mkdir -p ../data

echo ""
echo "✅ Setup complete!"
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""
echo "Next steps:"
echo ""
echo "  1. Edit config.yaml:"
echo "     - Add your Facebook email"
echo "     - Add your Facebook group URLs"
echo "     - Adjust location settings if needed"
echo ""
echo "  2. First run (saves your Facebook login session):"
echo "     source .venv/bin/activate"
echo "     python scrape.py --login"
echo "     → A browser will open. Log into Facebook manually."
echo "     → Your session is saved for future headless runs."
echo ""
echo "  3. Test a full scrape:"
echo "     python scrape.py"
echo ""
echo "  4. Set up cron (every 90 minutes):"
echo "     crontab -e"
echo "     Add this line:"
echo "     */90 * * * * cd $PWD && .venv/bin/python scrape.py >> logs/cron.log 2>&1"
echo ""
echo "  5. Once confirmed working, set headless=True in scrape.py"
echo "     (line ~107, launch_persistent_context)"
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
