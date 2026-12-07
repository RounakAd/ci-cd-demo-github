/* ============================================================================
   TaskFlow UI - application logic
   ============================================================================
   Plain vanilla JavaScript: one small state object, a few render functions and
   delegated event listeners. No framework, no build step, no dependencies.

   How it works
   ------------
   1. `state` holds the current filter/page. It is the single source of truth.
   2. Every user action mutates `state` and then calls refresh().
   3. refresh() fetches the list + the stats in parallel and re-renders.
   4. Task cards use event delegation: one listener on the container handles all
      status changes and deletes, so re-rendering never leaks listeners.

   The status dropdown of each card is built from `allowedNextStatuses`, which
   the API returns per task. That keeps the lifecycle rules on the server: the
   UI never needs to know them.
   ============================================================================ */
(function () {
    "use strict";

    const config = window.TASKFLOW_CONFIG || {};
    const api = window.TaskApi;

    const PAGE_SIZE = config.pageSize || 6;
    const SEARCH_DEBOUNCE_MS = config.searchDebounceMs || 300;

    /** Human labels for enum values coming from the API. */
    const STATUS_LABELS = {
        TODO: "To do",
        IN_PROGRESS: "In progress",
        DONE: "Done",
        ARCHIVED: "Archived"
    };

    const PRIORITY_LABELS = {
        LOW: "Low",
        MEDIUM: "Medium",
        HIGH: "High",
        CRITICAL: "Critical"
    };

    /** The whole UI state. Everything else is derived from it. */
    const state = {
        status: "",      // "" = all
        priority: "",    // "" = all
        query: "",       // search text
        page: 0,
        totalPages: 0
    };

    // ---- DOM shortcuts (looked up once) -----------------------------------
    const $ = (id) => document.getElementById(id);

    const el = {
        list: $("list"),
        pageInfo: $("page-info"),
        prev: $("prev"),
        next: $("next"),
        search: $("search"),
        priorityFilter: $("priority-filter"),
        statusFilter: $("status-filter"),
        form: $("task-form"),
        submitBtn: $("submit-btn"),
        toast: $("toast"),
        apiStatus: $("api-status"),
        apiStatusText: $("api-status-text"),
        appVersion: $("app-version"),
        footerVersion: $("footer-version"),
        kpi: {
            total: $("kpi-total"),
            completion: $("kpi-completion"),
            todo: $("kpi-todo"),
            progress: $("kpi-progress"),
            done: $("kpi-done"),
            overdue: $("kpi-overdue")
        }
    };

    // ---- Small utilities ---------------------------------------------------

    /**
     * Escapes text before it is interpolated into innerHTML.
     * Even though this UI is same-origin, task titles are user input: treating
     * them as HTML would be a stored-XSS hole the moment someone types a tag.
     */
    function escapeHtml(value) {
        if (value === null || value === undefined) {
            return "";
        }
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    /** "2026-12-09" -> "9 Dec 2026" (locale independent, no external library). */
    function formatDate(isoDate) {
        if (!isoDate) {
            return "";
        }
        const months = ["Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
        const parts = isoDate.split("-");
        if (parts.length !== 3) {
            return isoDate;
        }
        const month = months[parseInt(parts[1], 10) - 1] || parts[1];
        return `${parseInt(parts[2], 10)} ${month} ${parts[0]}`;
    }

    let toastTimer = null;

    /** Shows a transient message at the bottom of the screen. */
    function toast(message, kind = "ok") {
        el.toast.textContent = message;
        el.toast.className = `toast show ${kind}`;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => {
            el.toast.className = "toast";
        }, 3200);
    }

    /** Renders a friendly message for any error thrown by the API client. */
    function showError(error) {
        const details = (error.details || []).join(" · ");
        toast(details ? `${error.message} — ${details}` : error.message, "error");
    }

    // ---- Rendering ---------------------------------------------------------

    /** Renders the five KPI cards from GET /api/v1/tasks/stats. */
    function renderStats(stats) {
        el.kpi.total.textContent = stats.total;
        el.kpi.todo.textContent = stats.byStatus.TODO || 0;
        el.kpi.progress.textContent = stats.byStatus.IN_PROGRESS || 0;
        el.kpi.done.textContent = stats.byStatus.DONE || 0;
        el.kpi.overdue.textContent = stats.overdue || 0;
        el.kpi.completion.textContent = `${stats.completionRate}% complete`;
    }

    /** Builds the markup for one task card. */
    function renderTask(task) {
        const isClosed = task.status === "DONE" || task.status === "ARCHIVED";

        const description = task.description
            ? `<p class="task-desc">${escapeHtml(task.description)}</p>`
            : "";

        const assignee = task.assignee
            ? `<span class="badge plain"><span class="b-label">Owner</span> ${escapeHtml(task.assignee)}</span>`
            : "";

        const due = task.dueDate
            ? `<span class="badge plain"><span class="b-label">Due</span> ${formatDate(task.dueDate)}</span>`
            : "";

        const overdue = task.overdue
            ? `<span class="badge overdue">Overdue</span>`
            : "";

        // One <option> per legal transition, plus the current (disabled) one.
        const options = [`<option value="" selected disabled>Change status…</option>`]
            .concat((task.allowedNextStatuses || []).map(
                (status) => `<option value="${status}">${STATUS_LABELS[status] || status}</option>`))
            .join("");

        // A task with no legal next status gets a disabled select instead of an empty one.
        const selectDisabled = (task.allowedNextStatuses || []).length === 0 ? "disabled" : "";

        return `
            <article class="task ${isClosed ? "is-closed" : ""}" data-id="${task.id}" data-priority="${task.priority}">
                <div class="task-main">
                    <h3 class="task-title">${escapeHtml(task.title)}</h3>
                    ${description}
                    <div class="task-meta">
                        <span class="badge status-${task.status}">${STATUS_LABELS[task.status] || task.status}</span>
                        <span class="badge priority-${task.priority}">${PRIORITY_LABELS[task.priority] || task.priority}</span>
                        ${overdue}
                        ${assignee}
                        ${due}
                    </div>
                </div>
                <div class="task-actions">
                    <select class="status-select" data-action="status" ${selectDisabled}
                            aria-label="Change status">${options}</select>
                    <button class="btn tiny danger" data-action="delete" type="button"
                            title="Delete task">Delete</button>
                </div>
            </article>`;
    }

    /** Renders the list, the empty state and the pager. */
    function renderList(page) {
        if (!page.content || page.content.length === 0) {
            el.list.innerHTML = `
                <div class="empty">
                    <strong>No tasks here</strong>
                    <span>${state.query || state.status || state.priority
                        ? "Try clearing the filters."
                        : "Create your first task with the form on the left."}</span>
                </div>`;
        } else {
            el.list.innerHTML = page.content.map(renderTask).join("");
        }

        state.totalPages = page.totalPages || 0;
        const shownPage = (page.page || 0) + 1;
        el.pageInfo.textContent = state.totalPages === 0
            ? "No results"
            : `Page ${shownPage} of ${state.totalPages} · ${page.totalElements} task(s)`;

        el.prev.disabled = page.page <= 0;
        el.next.disabled = page.page + 1 >= state.totalPages;
    }

    // ---- Data loading ------------------------------------------------------

    /**
     * Fetches list + stats together and re-renders everything.
     * Both requests are independent, so Promise.all keeps the UI snappy.
     */
    async function refresh() {
        try {
            const [page, stats] = await Promise.all([
                api.list({
                    status: state.status,
                    priority: state.priority,
                    q: state.query,
                    page: state.page,
                    size: PAGE_SIZE
                }),
                api.stats()
            ]);

            // If a filter change left us beyond the last page, step back once.
            if (page.content.length === 0 && state.page > 0 && page.totalPages > 0) {
                state.page = page.totalPages - 1;
                return refresh();
            }

            renderList(page);
            renderStats(stats);
        } catch (error) {
            el.list.innerHTML = `
                <div class="empty">
                    <strong>Could not load tasks</strong>
                    <span>${escapeHtml(error.message)}</span>
                </div>`;
            showError(error);
        }
    }

    /** Checks /actuator/health and /api/v1/meta to fill the header pills. */
    async function loadMeta() {
        try {
            const [health, meta] = await Promise.all([api.health(), api.meta()]);
            const up = health && health.status === "UP";
            el.apiStatus.dataset.state = up ? "up" : "down";
            el.apiStatusText.textContent = up ? "API healthy" : "API degraded";

            if (meta && meta.version) {
                el.appVersion.textContent = `v${meta.version}`;
                el.footerVersion.textContent = meta.version;
            }
        } catch (error) {
            el.apiStatus.dataset.state = "down";
            el.apiStatusText.textContent = "API offline";
        }
    }

    // ---- Event handlers ----------------------------------------------------

    /** POST /api/v1/tasks */
    async function onCreate(event) {
        event.preventDefault();

        const title = $("input-title").value.trim();
        if (!title) {
            toast("Title is required", "error");
            $("input-title").focus();
            return;
        }

        const dueDate = $("input-dueDate").value;
        const payload = {
            title,
            description: $("input-description").value.trim() || null,
            priority: $("input-priority").value,
            assignee: $("input-assignee").value.trim() || null,
            dueDate: dueDate || null
        };

        el.submitBtn.disabled = true;
        try {
            await api.create(payload);
            el.form.reset();
            $("input-priority").value = "MEDIUM";
            state.page = 0;
            toast("Task created");
            await refresh();
        } catch (error) {
            showError(error);
        } finally {
            el.submitBtn.disabled = false;
        }
    }

    /**
     * Handles both actions inside a card via event delegation.
     * Listening on the container instead of each button means the handler
     * survives every re-render.
     */
    async function onListClick(event) {
        const card = event.target.closest(".task");
        if (!card) {
            return;
        }
        const id = card.dataset.id;
        const action = event.target.dataset.action;

        if (action === "delete") {
            const title = card.querySelector(".task-title").textContent;
            if (!window.confirm(`Delete "${title}"?`)) {
                return;
            }
            try {
                await api.remove(id);
                toast("Task deleted");
                await refresh();
            } catch (error) {
                showError(error);
            }
        }
    }

    /** PATCH /api/v1/tasks/{id}/status — triggered by the card dropdown. */
    async function onListChange(event) {
        if (event.target.dataset.action !== "status") {
            return;
        }
        const card = event.target.closest(".task");
        const id = card.dataset.id;
        const status = event.target.value;

        if (!status) {
            return;
        }

        try {
            await api.changeStatus(id, status);
            toast(`Moved to ${STATUS_LABELS[status] || status}`);
            await refresh();
        } catch (error) {
            // A 409 means the server rejected the transition: show why and resync.
            showError(error);
            await refresh();
        }
    }

    /** Status filter buttons. */
    function onStatusFilterClick(event) {
        const button = event.target.closest(".seg");
        if (!button) {
            return;
        }
        state.status = button.dataset.status || "";
        state.page = 0;
        el.statusFilter.querySelectorAll(".seg").forEach((seg) => {
            seg.classList.toggle("active", seg === button);
        });
        refresh();
    }

    /** Debounced search so we do not fire a request per keystroke. */
    let searchTimer = null;
    function onSearchInput(event) {
        clearTimeout(searchTimer);
        const value = event.target.value.trim();
        searchTimer = setTimeout(() => {
            state.query = value;
            state.page = 0;
            refresh();
        }, SEARCH_DEBOUNCE_MS);
    }

    function onPriorityChange(event) {
        state.priority = event.target.value;
        state.page = 0;
        refresh();
    }

    function onPrev() {
        if (state.page > 0) {
            state.page -= 1;
            refresh();
        }
    }

    function onNext() {
        if (state.page + 1 < state.totalPages) {
            state.page += 1;
            refresh();
        }
    }

    // ---- Wiring ------------------------------------------------------------

    el.form.addEventListener("submit", onCreate);
    el.list.addEventListener("click", onListClick);
    el.list.addEventListener("change", onListChange);
    el.statusFilter.addEventListener("click", onStatusFilterClick);
    el.search.addEventListener("input", onSearchInput);
    el.priorityFilter.addEventListener("change", onPriorityChange);
    el.prev.addEventListener("click", onPrev);
    el.next.addEventListener("click", onNext);

    // First paint: header pills, then the board.
    loadMeta();
    refresh();
})();
