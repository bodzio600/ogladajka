from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome')
    page = browser.new_page()
    page.goto(Path(__file__).with_name('demo.html').as_uri())
    page.wait_for_selector('main button:nth-child(4)')
    for key in ['ArrowRight','Enter','Enter','Enter']:
        page.keyboard.press(key)
    assert 'Wybrano' in page.inner_text('p')
    for _ in range(2):
        page.keyboard.press('Escape')
    page.click('#mode')
    page.click('#sync')
    page.wait_for_selector('p:has-text("403")')
    assert page.locator('main button').count()==4
    page.reload()
    assert page.locator('main button').count()==4
    browser.close()
