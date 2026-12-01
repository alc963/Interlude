import { Client } from 'pg';
import { expect, test } from '@playwright/test';

// Story: As a heavy music listener, I want to track my most played songs, so that I can share with my friends.
// Acceptance criterion from D2 Use case 2: Data is displayed for user on dashboard.
test('Given a listener with history, When they open the dashboard, Then their top tracks are shown', async ({ page }) => {
  const api_base_url = new URL(process.env.E2E_API_BASE_URL ?? 'http://127.0.0.1:8082');
  // The app's local API URL is fixed to port 8082; route it to this isolated test server.
  await page.route((url) => url.hostname === '127.0.0.1' && url.port === '8082', (route) => {
    const request_url = new URL(route.request().url());
    request_url.host = api_base_url.host;
    return route.continue({ url: request_url.toString() });
  });

  const suffix = Date.now().toString();
  const username = `u${suffix.slice(-10)}`;
  const email = `listener${suffix}@example.com`;

  // Given: the listener creates an account in the app.
  await page.goto('/signup');
  await page.getByPlaceholder('Username').fill(username);
  await page.getByPlaceholder('Email').fill(email);
  await page.getByPlaceholder('Password (8+ characters)').fill('test-password-123');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page).toHaveURL(/\/connect$/);

  const database = new Client({ connectionString: process.env.E2E_DATABASE_URL });
  await database.connect();
  let user_id;

  try {
    const user = await database.query('SELECT id FROM users WHERE email = $1', [email]);
    user_id = user.rows[0]?.id;
    expect(user_id).toBeTruthy();

    const plays = [
      ['spotify:track:repeat', 'Heavy Rotation', 1],
      ['spotify:track:repeat', 'Heavy Rotation', 2],
      ['spotify:track:repeat', 'Heavy Rotation', 3],
      ['spotify:track:once', 'One-Time Song', 4],
    ];
    // Given: the account has imported listening history.
    for (const [uri, name, minutesAgo] of plays) {
      await database.query(
        `INSERT INTO spotify_recently_played
          (user_id, track_uri, track_name, artist_name, album_name, played_at, created_at)
         VALUES ($1, $2, $3, 'Test Artist', 'Test Album', $4, now())`,
        [user_id, uri, name, new Date(Date.now() - minutesAgo * 60_000)],
      );
    }

    // When: they open their dashboard.
    await page.goto('/dashboard');

    // Then: the most-played songs and their play counts are visible.
    await expect(page.getByRole('heading', { name: 'Top Tracks' })).toBeVisible();
    await expect(page.getByRole('heading', { name: `Welcome back ${username}!` })).toBeVisible();
    const top_track = page.getByRole('row').filter({ hasText: 'Heavy Rotation' });
    const other_track = page.getByRole('row').filter({ hasText: 'One-Time Song' });
    await expect(top_track.getByRole('cell').nth(1)).toHaveText('Heavy Rotation');
    await expect(top_track.getByRole('cell').nth(4)).toHaveText('3');
    await expect(other_track.getByRole('cell').nth(4)).toHaveText('1');
  } finally {
    if (user_id) {
      await database.query('DELETE FROM spotify_recently_played WHERE user_id = $1', [user_id]);
      await database.query('DELETE FROM users WHERE id = $1', [user_id]);
    }
    await database.end();
  }
});
