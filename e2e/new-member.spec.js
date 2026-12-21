import { expect, test } from '@playwright/test';

test('a new member can sign up, add skills and look for matches', async ({ page }) => {
  // A new email every time, because an email can only be registered once
  const email = `e2e+${Date.now()}@example.com`;

  // Sign up
  await page.goto('/signup');
  await page.getByLabel('First name').fill('Test');
  await page.getByLabel('Last name').fill('Member');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill(crypto.randomUUID());
  await page.getByRole('button', { name: 'Create account' }).click();

  // Complete the profile
  await expect(page.getByRole('heading', { name: 'Welcome, Test' })).toBeVisible();
  await page.getByLabel('About me').fill('Created by the automatic staging test.');
  await page.getByLabel('Phone number').fill('+94 77 000 0000');
  await page.getByLabel('Country').fill('Sri Lanka');
  await page.getByLabel('City').fill('Colombo');
  await page.getByRole('button', { name: 'Save and continue' }).click();

  // Add one skill to teach and one to learn. The names never change, so the skill list stays short.
  await expect(page.getByRole('heading', { name: 'My skills' })).toBeVisible();
  await addSkill(page, 'Skills I teach', 'E2E teaching');
  await addSkill(page, 'Skills I want to learn', 'E2E learning');

  // Nobody teaches "E2E learning", so the matches page must say exactly this
  await page.getByRole('link', { name: 'See matches' }).click();
  await expect(page.getByRole('heading', { name: 'Discover' })).toBeVisible();
  await expect(page.getByText('No matches yet')).toBeVisible();
});

async function addSkill(page, sectionTitle, skillName) {
  const section = page.locator('section').filter({ hasText: sectionTitle });
  await section.getByRole('button', { name: 'Add a skill' }).click();

  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Skill', { exact: true }).fill(skillName);
  await dialog.getByRole('button', { name: 'Add skill' }).click();

  await expect(dialog).toBeHidden();
  await expect(section.getByText(skillName)).toBeVisible();
}
