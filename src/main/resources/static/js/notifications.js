(() => {
    "use strict";

    const API_BASE = "/api/notifications";
    const POLL_INTERVAL_MS = 15_000;
    const PAGE_SIZE = 10;

    document.addEventListener("DOMContentLoaded", () => {
        document.querySelectorAll(".notification").forEach(initializeNotificationCenter);
    });

    function initializeNotificationCenter(root) {
        if (root.dataset.notificationsInitialized === "true") {
            return;
        }
        root.dataset.notificationsInitialized = "true";
        root.classList.add("notification-center");

        const bellButton = element("button", "btn notification-bell-button");
        bellButton.type = "button";
        bellButton.setAttribute("aria-label", "Open notifications");
        bellButton.setAttribute("aria-expanded", "false");

        const bellIcon = element("i", "far fa-bell");
        bellIcon.setAttribute("aria-hidden", "true");
        const badge = element("span", "notification-badge");
        badge.hidden = true;
        bellButton.append(bellIcon, badge);

        const panel = element("section", "notification-panel");
        panel.hidden = true;
        panel.setAttribute("aria-label", "Notifications");

        const header = element("div", "notification-panel-header");
        const title = element("h2", "notification-panel-title", "Notifications");
        const markAllButton = element("button", "notification-mark-all", "Mark shown read");
        markAllButton.type = "button";
        markAllButton.hidden = true;
        header.append(title, markAllButton);

        const content = element("div", "notification-panel-content");
        panel.append(header, content);
        root.replaceChildren(bellButton, panel);

        let isOpen = false;
        let unreadCount = 0;
        let loadedNotifications = [];
        let countRequestInProgress = false;
        let listRequestInProgress = false;

        const loadedUnreadIds = () => loadedNotifications
            .filter((notification) => !notification.read)
            .map((notification) => notification.id);

        const updateMarkAllVisibility = () => {
            markAllButton.hidden = unreadCount === 0 || loadedUnreadIds().length === 0;
        };

        const setUnreadCount = (count) => {
            unreadCount = Math.max(0, Number(count) || 0);
            badge.textContent = unreadCount > 99 ? "99+" : String(unreadCount);
            badge.hidden = unreadCount === 0;
            updateMarkAllVisibility();
            bellButton.setAttribute(
                "aria-label",
                unreadCount === 0
                    ? "Open notifications"
                    : `Open notifications, ${unreadCount} unread`
            );
        };

        const loadUnreadCount = async () => {
            if (countRequestInProgress) {
                return;
            }
            countRequestInProgress = true;
            try {
                const response = await apiRequest(`${API_BASE}/unread-count`);
                setUnreadCount(response.unreadCount);
            } catch (error) {
                if (isOpen) {
                    renderError(content, error.message, () => refreshAll());
                }
            } finally {
                countRequestInProgress = false;
            }
        };

        const loadNotifications = async ({showLoading = true} = {}) => {
            if (listRequestInProgress) {
                return;
            }
            listRequestInProgress = true;
            loadedNotifications = [];
            updateMarkAllVisibility();
            if (showLoading) {
                renderStatus(content, "Loading notifications…", "loading");
            }

            try {
                const response = await apiRequest(`${API_BASE}?page=0&size=${PAGE_SIZE}`);
                loadedNotifications = response.items || [];
                updateMarkAllVisibility();
                renderNotifications(content, loadedNotifications, async (notification, item) => {
                    item.disabled = true;
                    try {
                        if (!notification.read) {
                            await apiRequest(`${API_BASE}/${notification.id}/read`, {method: "PATCH"});
                            notification.read = true;
                            item.classList.remove("is-unread");
                            item.querySelector(".notification-unread-dot").hidden = true;
                            setUnreadCount(unreadCount - 1);
                        }

                        if (notification.targetUrl) {
                            window.location.assign(notification.targetUrl);
                        } else {
                            item.disabled = false;
                        }
                    } catch (error) {
                        item.disabled = false;
                        renderError(content, error.message, () => refreshAll());
                    }
                });
            } catch (error) {
                loadedNotifications = [];
                updateMarkAllVisibility();
                renderError(content, error.message, () => loadNotifications());
            } finally {
                listRequestInProgress = false;
            }
        };

        const refreshAll = async ({showLoading = true} = {}) => {
            await Promise.allSettled([
                loadUnreadCount(),
                loadNotifications({showLoading})
            ]);
        };

        const setOpen = (open) => {
            isOpen = open;
            panel.hidden = !open;
            bellButton.setAttribute("aria-expanded", String(open));
            if (open) {
                refreshAll();
            }
        };

        bellButton.addEventListener("click", () => setOpen(!isOpen));

        markAllButton.addEventListener("click", async () => {
            const notificationIds = loadedUnreadIds();
            if (notificationIds.length === 0) {
                updateMarkAllVisibility();
                return;
            }

            markAllButton.disabled = true;
            markAllButton.textContent = "Marking…";
            try {
                await apiRequest(`${API_BASE}/read-all`, {
                    method: "PATCH",
                    headers: {"Content-Type": "application/json"},
                    body: JSON.stringify({notificationIds})
                });
                await refreshAll({showLoading: false});
            } catch (error) {
                renderError(content, error.message, () => refreshAll());
            } finally {
                markAllButton.disabled = false;
                markAllButton.textContent = "Mark shown read";
            }
        });

        document.addEventListener("click", (event) => {
            if (isOpen && !root.contains(event.target)) {
                setOpen(false);
            }
        });

        document.addEventListener("keydown", (event) => {
            if (isOpen && event.key === "Escape") {
                setOpen(false);
                bellButton.focus();
            }
        });

        document.addEventListener("visibilitychange", () => {
            if (!document.hidden) {
                loadUnreadCount();
                if (isOpen) {
                    loadNotifications({showLoading: false});
                }
            }
        });

        loadUnreadCount();
        const pollTimer = window.setInterval(() => {
            if (!document.hidden) {
                loadUnreadCount();
                if (isOpen) {
                    loadNotifications({showLoading: false});
                }
            }
        }, POLL_INTERVAL_MS);
        window.addEventListener("pagehide", () => window.clearInterval(pollTimer), {once: true});
    }

    function renderNotifications(container, notifications, onSelect) {
        container.replaceChildren();
        if (notifications.length === 0) {
            renderStatus(container, "You have no notifications yet.", "empty");
            return;
        }

        const list = element("div", "notification-list");
        notifications.forEach((notification) => {
            const item = element(
                "button",
                `notification-item${notification.read ? "" : " is-unread"}`
            );
            item.type = "button";

            const body = element("span", "notification-item-body");
            const message = element("span", "notification-message", notification.message || "New notification");
            const metadata = element("span", "notification-metadata");
            const targetLabel = notificationTargetLabel(notification.targetUrl);
            if (targetLabel && !message.textContent.includes(targetLabel)) {
                body.append(message, element("span", "notification-target", targetLabel));
            } else {
                body.append(message);
            }
            if (notification.actorUsername) {
                metadata.append(element("span", "notification-actor", `@${notification.actorUsername}`));
            }
            metadata.append(element("time", "notification-time", formatRelativeTime(notification.createdAt)));
            body.append(metadata);

            const unreadDot = element("span", "notification-unread-dot");
            if (notification.read) {
                unreadDot.hidden = true;
            } else {
                unreadDot.setAttribute("aria-label", "Unread");
            }
            item.append(body, unreadDot);
            item.addEventListener("click", () => onSelect(notification, item));
            list.append(item);
        });
        container.append(list);
    }

    function renderStatus(container, message, state) {
        container.replaceChildren(element("div", `notification-status notification-${state}`, message));
    }

    function renderError(container, message, retry) {
        const wrapper = element("div", "notification-status notification-error");
        wrapper.append(element("span", "", message || "Notifications could not be loaded."));
        const retryButton = element("button", "notification-retry", "Retry");
        retryButton.type = "button";
        retryButton.addEventListener("click", retry);
        wrapper.append(retryButton);
        container.replaceChildren(wrapper);
    }

    async function apiRequest(url, options = {}) {
        const headers = new Headers(options.headers || {});
        headers.set("Accept", "application/json");

        const method = (options.method || "GET").toUpperCase();
        if (method !== "GET" && method !== "HEAD") {
            const csrfToken = document.querySelector('meta[name="_csrf"]')?.content
                || document.querySelector('input[name="_csrf"]')?.value;
            const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content
                || "X-CSRF-TOKEN";
            if (!csrfToken) {
                throw new Error("Your security token is missing. Refresh the page and try again.");
            }
            headers.set(csrfHeader, csrfToken);
        }

        const response = await fetch(url, {
            ...options,
            method,
            headers,
            credentials: "same-origin"
        });

        if (response.redirected && new URL(response.url).pathname.startsWith("/login")) {
            window.location.assign(response.url);
            throw new Error("Your session has expired. Redirecting to login…");
        }
        if (!response.ok) {
            throw new Error(response.status === 403
                ? "You are not allowed to update these notifications."
                : "Notifications could not be loaded. Please try again.");
        }
        if (response.status === 204) {
            return null;
        }

        const contentType = response.headers.get("content-type") || "";
        if (!contentType.includes("application/json")) {
            throw new Error("Your session may have expired. Refresh the page and sign in again.");
        }
        return response.json();
    }

    function formatRelativeTime(value) {
        const date = value ? new Date(value) : null;
        if (!date || Number.isNaN(date.getTime())) {
            return "";
        }

        const seconds = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));
        if (seconds < 60) return "just now";
        if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`;
        if (seconds < 86_400) return `${Math.floor(seconds / 3600)}h ago`;
        if (seconds < 604_800) return `${Math.floor(seconds / 86_400)}d ago`;
        return date.toLocaleDateString();
    }

    function notificationTargetLabel(targetUrl) {
        if (!targetUrl) {
            return "";
        }
        const match = targetUrl.match(/^\/solution\/(\d+)/);
        return match ? `Question #${match[1]}` : "";
    }

    function element(tagName, className, text) {
        const node = document.createElement(tagName);
        if (className) {
            node.className = className;
        }
        if (text !== undefined) {
            node.textContent = text;
        }
        return node;
    }
})();
