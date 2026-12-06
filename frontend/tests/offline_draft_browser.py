"""Local Vite + Chromium component acceptance; all API responses are synthetic."""
import os
from urllib.parse import urlparse
from playwright.sync_api import sync_playwright, expect

base = os.environ.get("MEDIAOS_LOCAL_VITE_URL", "http://127.0.0.1:4173")
u = urlparse(base)
if u.scheme != "http" or u.hostname not in ("127.0.0.1", "localhost") or u.username or u.password or u.path not in ("", "/") or u.query or u.fragment:
    raise SystemExit("Local loopback Vite origin required")
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=os.environ.get("CHROMIUM_PATH", "/usr/bin/chromium"), args=["--no-sandbox"])
    page = browser.new_page()
    page.route("**/*", lambda route: route.continue_() if urlparse(route.request.url).hostname in ("127.0.0.1", "localhost") else route.abort())
    page.goto(base.rstrip("/") + "/tests/offline-draft-browser.html")
    page.get_by_role("button", name="Prepare offline v2 input").click()
    page.get_by_label("Revision JSON").fill('{"synthetic":"revision"}')
    page.get_by_label("Independent QA JSON").fill('{"synthetic":"qa"}')
    page.get_by_role("button", name="Validate offline revision and QA").click()
    save = page.get_by_role("button", name="Save validated offline draft")
    expect(save).to_be_disabled()
    confirm = page.get_by_role("checkbox", name="I explicitly accept saving", exact=False)
    confirm.check()
    expect(save).to_be_enabled()
    page.get_by_label("Independent QA JSON").fill('{"synthetic":"edited"}')
    expect(save).to_have_count(0)
    page.get_by_role("button", name="Validate offline revision and QA").click()
    expect(save).to_be_disabled()
    confirm.check()
    save.click()
    expect(page.get_by_role("alert")).to_be_visible()
    page.get_by_role("button", name="Validate offline revision and QA").click()
    confirm.check()
    save.click()
    expect(page.get_by_text("Saved offline unattested draft. Approval remains blocked.")).to_be_visible()
    expect(page.locator("body")).to_have_attribute("data-import-requests", "2")
    page.get_by_role("button", name="Open saved offline draft").click()
    expect(page.get_by_label("Opened draft")).to_have_text("11111111-1111-4111-8111-111111111111")
    browser.close()
print("PASS: synthetic component confirmation, invalidation, retry identity and open receipt")
