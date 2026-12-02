"""Verify published assets, README parity, and responsive case-study controls."""
from __future__ import annotations

import re
from hashlib import sha256
from pathlib import Path
from urllib.parse import urlsplit

from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
site = (DOCS / "index.html").read_text(encoding="utf-8")
readme = (ROOT / "README.md").read_text(encoding="utf-8")
script = (DOCS / "assets/site.js").read_text(encoding="utf-8")

entries = re.findall(r"\['([^']+)','([^']+)','([^']+)','([^']+)'\]", script.split("const gallery=", 1)[0])
readme_entries = re.findall(
    r"^### (\d{2})\. ([^\n]+)\n([^\n]+)\n\n\[!\[[^\]]+\]\(([^)]+)\)\]\(([^)]+)\)",
    readme, re.M,
)
assert len(entries) == len(readme_entries) == 24
assert len({item[0] for item in entries}) == 24
full_hashes = set()
preview_hashes = set()
for index, ((stem, title, category, caption), (number, heading, note, preview_link, full_link)) in enumerate(zip(entries, readme_entries), 1):
    assert number == f"{index:02d}" and heading == title and note == caption, stem
    assert category in {"overview", "data", "method", "results", "verification"}
    assert preview_link == f"docs/assets/figures/previews/{stem}.png"
    assert full_link == f"docs/assets/figures/full/{stem}.png"
    for link, size, hashes in ((preview_link, (960, 600), preview_hashes), (full_link, (1440, 900), full_hashes)):
        path = ROOT / link
        with Image.open(path) as image:
            assert image.size == size, link
            image.verify()
        hashes.add(sha256(path.read_bytes()).hexdigest())
assert len(full_hashes) == len(preview_hashes) == 24

links_section = site.split('<section id="links">', 1)[1].split("</section>", 1)[0]
table_links = re.findall(r'<a href="(https://[^"]+)"', links_section)
assert table_links == [
    "https://github.com/rohaan2802/FootBall_Pass_Predictor",
    "https://rohaan2802.github.io/FootBall_Pass_Predictor/",
    "https://dtai.cs.kuleuven.be/events/MLSA18/challenge.php",
]
ids = set(re.findall(r'\bid="([^"]+)"', site))
for target in re.findall(r'<a\b[^>]*\bhref="([^"]+)"', site):
    parsed = urlsplit(target)
    if parsed.scheme:
        assert parsed.scheme == "https", target
    elif target.startswith("#"):
        assert target[1:] in ids, target
    else:
        assert (DOCS / parsed.path).is_file(), target
for target in ("assets/favicon.svg", "assets/site.css", "assets/site.js", "assets/reports/verified_metrics.csv"):
    assert (DOCS / target).is_file(), target
assert site.index('id="gallery-section"') < site.index('id="limits"') < site.index('id="author"')
assert 'https://' not in site.split('<section id="gallery-section">', 1)[1].split('</section>', 1)[0]
assert 'Repository and Pages links are reserved' not in site + readme
assert re.findall(r'href="(#[^"]+)"', site.split('<nav class="nav-links"', 1)[1].split("</nav>", 1)[0])[-1] == "#author"
assert readme.rfind("## Author") > readme.rfind("### 24.")
assert "C:\\Users\\" not in (ROOT / "reports/verified_run.txt").read_text(encoding="utf-8")
print("Static checks passed: 24 unique image pairs, README parity, local assets and three table links.")

with sync_playwright() as playwright:
    try:
        browser = playwright.chromium.launch(headless=True)
    except Exception:
        browser = playwright.chromium.launch(channel="msedge", headless=True)
    url = (DOCS / "index.html").as_uri()
    for width, height, columns in ((1440, 900, 3), (1280, 800, 2), (1024, 768, 2), (390, 844, 1), (320, 720, 1)):
        page = browser.new_page(viewport={"width": width, "height": height}, has_touch=width <= 390, is_mobile=width <= 390)
        page.goto(url, wait_until="domcontentloaded")
        assert page.locator(".gallery .figure").count() == 24
        page.wait_for_function("[...document.querySelectorAll('.gallery img')].every(image => image.naturalWidth === 960)")
        assert page.locator(".nav").evaluate("element => getComputedStyle(element).position === 'fixed'")
        assert page.locator("#overview").evaluate("element => element.getBoundingClientRect().top >= document.querySelector('.nav').getBoundingClientRect().bottom - 1")
        page.evaluate("scrollTo(0, 800)")
        page.wait_for_function("scrollY > 500")
        assert page.locator(".nav").evaluate("element => Math.abs(element.getBoundingClientRect().top) < 1")
        page.evaluate("scrollTo(0, 0)")
        if width > 1280:
            assert page.locator('nav a[href="#author"]').evaluate("element => element.getBoundingClientRect().right < innerWidth - 48")
            assert page.locator('.flow div').first.evaluate("element => parseFloat(getComputedStyle(element, '::after').right) < -20")
        for theme in ("light", "dark"):
            page.evaluate("theme => localStorage.setItem('fpp-theme', theme)", theme)
            page.reload(wait_until="domcontentloaded")
            assert page.locator("html").get_attribute("data-theme") == theme
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"), (width, theme)
            assert page.locator(".gallery").evaluate("element => getComputedStyle(element).gridTemplateColumns.split(' ').length") == columns
            assert page.locator(".figure img").first.evaluate("element => getComputedStyle(element).objectFit") == "contain"
            assert page.locator(".figure img").first.evaluate("element => Math.abs(element.clientWidth / element.clientHeight - 1.6) < 0.02")
            assert page.locator("#icon-sun" if theme == "dark" else "#icon-moon").is_visible()
        page.locator("#theme").click()
        assert page.locator("html").get_attribute("data-theme") == "light"
        assert page.locator("#run .copy-command").count() == 2
        for block in page.locator("#run .code-wrap").all():
            overflowing = block.evaluate("element => element.scrollWidth > element.clientWidth + 1")
            assert block.locator("xpath=following-sibling::div[contains(@class,'scroll-control')]").is_hidden() == (not overflowing)
            if width > 620:
                assert not overflowing, (width, "run commands should fit without desktop scrolling")
        if width <= 620:
            assert page.locator(".step-number").first.is_visible()
            assert page.locator(".step-number").first.text_content().strip() == "Step 01"
            assert page.locator(".flow div").first.evaluate("element => getComputedStyle(element, '::after').display === 'none'")
            assert page.locator("#run .code-wrap").last.evaluate("element => element.scrollWidth > element.clientWidth")
        if width == 1440:
            page.evaluate("Object.defineProperty(navigator, 'clipboard', {configurable:true, value:{writeText: async text => {window.__copiedCommands=text}}})")
            page.locator("#run .copy-command").first.click()
            assert page.locator("#run .copy-command").first.locator("span").inner_text() == "Copied"
            assert "scripts\\build.bat" in page.evaluate("window.__copiedCommands")
        if width <= 390:
            slider = page.locator("#links .scroll-control input")
            assert slider.is_visible()
            slider.evaluate("element => {element.value='1000';element.dispatchEvent(new Event('input',{bubbles:true}))}")
            assert page.locator("#links .table-wrap").evaluate("element => element.scrollLeft > 0")
        page.locator("#figure-search").fill("Top-1")
        assert page.locator(".gallery .figure:visible").count() == 1
        page.locator("#figure-search").fill("")
        page.locator('.chip[data-filter="results"]').click()
        assert page.locator(".gallery .figure:visible").count() > 1
        page.locator('.chip[data-filter="all"]').click()
        page.locator(".gallery .figure").first.click()
        assert "open" in (page.locator("#modal").get_attribute("class") or "")
        page.wait_for_function("document.querySelector('#modal-image').naturalWidth === 1440")
        assert page.locator("#modal-image").evaluate("image => image.getBoundingClientRect().width <= image.parentElement.clientWidth + 1 && image.getBoundingClientRect().height <= image.parentElement.clientHeight + 1")
        page.locator("#next-modal").click()
        assert "MLSA18-style CSV schema" in page.locator("#modal-title").inner_text()
        page.keyboard.press("ArrowRight")
        assert "Local data profile" in page.locator("#modal-title").inner_text()
        page.locator("#previous-modal").click()
        assert "MLSA18-style CSV schema" in page.locator("#modal-title").inner_text()
        page.locator("#next-modal").click()
        if width <= 390:
            page.evaluate("""() => {const stage=document.querySelector('.modal-stage');
              const touch=x=>new Touch({identifier:1,target:stage,clientX:x,clientY:100});
              stage.dispatchEvent(new TouchEvent('touchstart',{bubbles:true,changedTouches:[touch(230)]}));
              stage.dispatchEvent(new TouchEvent('touchend',{bubbles:true,changedTouches:[touch(60)]}));}""")
            assert "CSV and XLS roles" in page.locator("#modal-title").inner_text()
        page.locator("#zoom-modal").click()
        assert page.locator("#zoom-modal").get_attribute("aria-pressed") == "true"
        assert page.locator(".modal-stage").evaluate("element => element.scrollWidth > element.clientWidth")
        if width <= 390:
            assert page.locator(".modal-stage").evaluate("element => element.scrollWidth > element.clientWidth")
        page.keyboard.press("Escape")
        assert "open" not in (page.locator("#modal").get_attribute("class") or "")
        if width <= 1280:
            assert page.locator(".menu-bars").is_visible()
            page.locator("#menu").click()
            assert page.locator("#menu").get_attribute("aria-expanded") == "true"
            assert page.locator(".menu-close").is_visible()
            assert page.locator("#nav-links").evaluate("element => element.scrollHeight > element.clientHeight")
            page.locator("#nav-links").evaluate("element => element.scrollTop = element.scrollHeight")
            assert page.locator("#nav-links").evaluate("element => element.scrollTop > 0")
        page.locator('nav a[href="#author"]').click()
        page.wait_for_function('document.querySelector(\'nav a[href="#author"]\').classList.contains("active")')
        assert page.locator("#to-top").evaluate("element => element.classList.contains('show')")
        page.locator("#to-top").click()
        page.wait_for_function("window.scrollY < 100")
        print(f"Browser checks passed: {width} × {height}, light and dark.")
        page.close()
    browser.close()
