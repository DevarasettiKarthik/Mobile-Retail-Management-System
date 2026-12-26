"use strict";
// Shared sign-out for the service and participant pages.
// Products and giveaways keep their existing working sign-out handlers.
(() => {
    const button = document.getElementById("admin-shared-logout");
    const notice = document.getElementById("admin-nav-notice");
    if (!button || !notice) return;
    button.disabled = false;

    button.addEventListener("click", async () => {
        if (button.disabled) return;
        button.disabled = true;
        notice.hidden = true;
        try {
            const tokenResponse = await fetch("/api/admin/csrf", {
                credentials: "same-origin",
                cache: "no-store"
            });
            if (tokenResponse.redirected || tokenResponse.status === 401) {
                location.replace("/login");
                return;
            }
            if (!tokenResponse.ok) throw Error("Could not obtain the security token.");
            const token = await tokenResponse.json();
            if (token.headerName !== "X-CSRF-TOKEN" || typeof token.token !== "string" || !token.token) {
                throw Error("Could not obtain the security token.");
            }
            const response = await fetch("/logout", {
                method: "POST",
                headers: { [token.headerName]: token.token },
                credentials: "same-origin",
                cache: "no-store"
            });
            if (!response.ok || !response.redirected ||
                new URL(response.url).origin !== location.origin ||
                new URL(response.url).pathname !== "/") {
                throw Error("Sign out failed. Please refresh and try again.");
            }
            location.replace("/");
        } catch (_) {
            notice.textContent = "Unable to sign out. Please refresh and try again.";
            notice.hidden = false;
            button.disabled = false;
        }
    });
})();
