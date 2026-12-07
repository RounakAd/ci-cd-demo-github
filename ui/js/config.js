/* ============================================================================
   TaskFlow UI - configuration
   ============================================================================
   THIS IS THE ONLY FILE YOU NEED TO EDIT to point the UI at a different API.

   apiBaseUrl semantics:
     ""                        -> same origin. Use this when
                                    (a) Spring Boot serves the UI at :8080, or
                                    (b) nginx serves the UI and proxies /api to
                                        the backend (the docker compose setup).
     "http://localhost:8080"   -> the UI runs on another port (e.g. `npx serve`
                                    on :3000) and calls the API directly.
                                    The API must allow that origin in CORS;
                                    see app.cors.allowed-origins in
                                    src/main/resources/application.yml.

   Note: this file is a plain script (not an ES module) on purpose, so the UI
   works from file://, from nginx and from the Spring Boot jar without any
   bundler or server configuration.
   ============================================================================ */
window.TASKFLOW_CONFIG = {
    // Leave empty for same-origin (recommended). Set a full URL for split deployments.
    apiBaseUrl: "",

    // How many tasks per page (the API caps this at 100).
    pageSize: 6,

    // Debounce delay for the search box, in milliseconds.
    searchDebounceMs: 300
};
