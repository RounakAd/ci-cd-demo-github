/* ============================================================================
   TaskFlow UI - API client
   ============================================================================
   A thin wrapper around fetch() for /api/v1. Nothing else in the UI calls
   fetch directly, so the endpoints, error handling and headers live in exactly
   one place.

   Exposed as window.TaskApi with one method per REST endpoint:
     list({status, priority, q, page, size})  GET    /api/v1/tasks
     get(id)                                  GET    /api/v1/tasks/{id}
     create(payload)                          POST   /api/v1/tasks
     update(id, payload)                      PUT    /api/v1/tasks/{id}
     changeStatus(id, status)                 PATCH  /api/v1/tasks/{id}/status
     remove(id)                               DELETE /api/v1/tasks/{id}
     stats()                                  GET    /api/v1/tasks/stats
     meta()                                   GET    /api/v1/meta
     health()                                 GET    /actuator/health
   ============================================================================ */
(function () {
    "use strict";

    // Read the base URL once; strip a trailing slash so paths never become "//api".
    const config = window.TASKFLOW_CONFIG || {};
    const BASE = (config.apiBaseUrl || "").replace(/\/+$/, "");

    /**
     * Performs a request and normalises the two kinds of failure we care about:
     *   * HTTP error  -> Error with .status and .details (from the ApiError body)
     *   * network/off -> Error with .status = 0
     *
     * @param {string} path    path starting with "/", e.g. "/api/v1/tasks"
     * @param {object} options fetch options
     * @returns {Promise<any>} parsed JSON body, or null for 204 No Content
     */
    async function request(path, options = {}) {
        let response;

        try {
            response = await fetch(BASE + path, {
                headers: { "Content-Type": "application/json", Accept: "application/json" },
                ...options
            });
        } catch (networkError) {
            // fetch() only rejects for network-level problems (DNS, CORS, server down).
            const error = new Error("Cannot reach the API. Is the backend running?");
            error.status = 0;
            error.details = [];
            throw error;
        }

        // 204 has no body: trying to parse it would throw.
        if (response.status === 204) {
            return null;
        }

        const text = await response.text();
        let body = null;
        if (text) {
            try {
                body = JSON.parse(text);
            } catch (parseError) {
                body = null;
            }
        }

        if (!response.ok) {
            const error = new Error((body && body.message) || `Request failed (${response.status})`);
            error.status = response.status;
            error.details = (body && body.details) || [];
            throw error;
        }

        return body;
    }

    /** Builds "?a=1&b=2" skipping empty values, so the API sees only real filters. */
    function query(params) {
        const search = new URLSearchParams();
        Object.entries(params).forEach(([key, value]) => {
            if (value !== undefined && value !== null && value !== "") {
                search.append(key, value);
            }
        });
        const qs = search.toString();
        return qs ? `?${qs}` : "";
    }

    window.TaskApi = {
        /** @returns {Promise<{content: object[], page: number, totalPages: number, totalElements: number}>} */
        list(params = {}) {
            return request(`/api/v1/tasks${query(params)}`);
        },

        get(id) {
            return request(`/api/v1/tasks/${encodeURIComponent(id)}`);
        },

        create(payload) {
            return request("/api/v1/tasks", { method: "POST", body: JSON.stringify(payload) });
        },

        update(id, payload) {
            return request(`/api/v1/tasks/${encodeURIComponent(id)}`, {
                method: "PUT",
                body: JSON.stringify(payload)
            });
        },

        changeStatus(id, status) {
            return request(`/api/v1/tasks/${encodeURIComponent(id)}/status`, {
                method: "PATCH",
                body: JSON.stringify({ status })
            });
        },

        remove(id) {
            return request(`/api/v1/tasks/${encodeURIComponent(id)}`, { method: "DELETE" });
        },

        stats() {
            return request("/api/v1/tasks/stats");
        },

        meta() {
            return request("/api/v1/meta");
        },

        health() {
            return request("/actuator/health");
        }
    };
})();
