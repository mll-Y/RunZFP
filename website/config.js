/*
 * RunZ website settings. This is the only file you need to change.
 *
 * Never put API keys, passwords, private server addresses (such as the EduCloud VPN server),
 * GPS routes or personal run histories in here. Everything in this file is public.
 */
window.RUNZ_CONFIG = {
  /*
   * Public link to the Android app (for example a Play Store page or a release page).
   * Leave it empty until a real link exists: the site then shows "Android download coming soon".
   * Only https:// links are used.
   */
  downloadUrl: "",

  /*
   * Leaderboard source. Points at this site's OWN proxy (a Cloudflare Pages
   * Function at /api/board) which holds the service token server-side and
   * forwards to the real API. The browser never sees the token.
   * The site calls:  GET /api/board?mode=endless&limit=10
   * and expects:     {"entries": [{"rank": 1, "displayName": "Nickname", "score": 1234}]}
   * (the same answer shape as the group's server). Only https:// is used, never plain http.
   * The API must allow this site's origin with CORS.
   */
  leaderboardApiUrl: "/api/board",

  /*
   * While there is no public API: true shows clearly labelled example scores,
   * false shows only "Leaderboard coming soon".
   */
  showExampleScores: true,
};
