"""Run against the isolated local Vite + Spring test stack only."""
import os
import re

from playwright.sync_api import expect, sync_playwright


URL = "http://localhost:8080" if os.getenv("SUPPLY_TEST_PORT") == "8080" else "http://127.0.0.1:5173"
LOGIN = "synthetic.admin"


def main():
    password = os.environ["SUPPLY_SYNTHETIC_PASSWORD"]
    with sync_playwright() as pw:
        browser = pw.chromium.launch()
        page = browser.new_page(viewport={"width": 1440, "height": 900})
        page.set_default_timeout(10000)
        page.goto(URL)
        page.get_by_label("Логин").wait_for()
        create = page.get_by_role("button", name="Создать администратора")
        if create.is_visible():
            page.get_by_label("ФИО администратора").fill("Тестовый администратор")
            page.get_by_label("Логин").fill(LOGIN)
            page.get_by_label(re.compile("^Пароль")).fill(password)
            page.get_by_label("Подтверждение пароля").fill(password)
            create.click()
            page.get_by_text("Выйти", exact=True).click()
        page.get_by_label("Логин").fill(LOGIN)
        page.get_by_label(re.compile("^Пароль")).fill(password)
        page.get_by_role("button", name="Войти").click()
        logout = page.get_by_text("Выйти", exact=True)
        expect(logout).to_be_visible()
        page.reload()
        expect(logout).to_be_visible()
        logout.click()
        expect(page.get_by_role("button", name="Войти")).to_be_visible()
        browser.close()
        print("PASS login, reload, logout")


if __name__ == "__main__":
    main()
