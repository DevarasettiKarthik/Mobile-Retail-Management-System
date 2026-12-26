"use strict";

(async () => {
    const list = document.getElementById("giveaway-list");
    const message = document.getElementById("giveaway-message");

    if (!list || !message) return;
    try {
        const config = await window.SailajaStorefront.config();
        if (!config.giveawaysEnabled) return;
        document.querySelectorAll('#giveaways, a[href="#giveaways"]').forEach(el => el.hidden = false);
    } catch (_) { return; }

    function element(tag, text = "", className = "") {
        const node = document.createElement(tag);
        node.textContent = text;
        if (className) node.className = className;
        return node;
    }

    function showMessage(text) {
        message.textContent = text;
    }

    function formatDate(value) {
        if (typeof value !== "string" ||
            !/^\d{4}-\d{2}-\d{2}$/.test(value)) return "";
        const date = new Date(value + "T00:00:00Z");
        if (Number.isNaN(date.getTime())) return "";
        return new Intl.DateTimeFormat("en-IN", {
            day: "numeric", month: "short", year: "numeric",
            timeZone: "UTC"
        }).format(date);
    }

    function imagePath(value) {
        if (typeof value !== "string" || value.includes("..")) return null;
        const path = value.replace(/^(?:\.\/|\/)/, "");
        if (!path.startsWith("IMAGES/")) return null;
        if (!/^[A-Za-z0-9][A-Za-z0-9._-]*\.(jpg|jpeg|png|webp)$/i.test(path.slice(7))) {
            return null;
        }
        return "/" + path;
    }

    function createCard(g) {
        const card = element("article", "", "giveaway-card");
        const details = element("div", "", "giveaway-details");
        const completed = g.status === "COMPLETED";

        const path = imagePath(g.imageUrl);
        if (path) {
            const img = document.createElement("img");
            img.src = path;
            img.alt = g.title;
            img.loading = "lazy";
            img.className = "giveaway-image";
            img.addEventListener("error", () => img.remove(), { once: true });
            card.append(img);
        }

        details.append(
            element("span",
                completed ? "Completed" : "Published",
                "giveaway-status" + (completed ? " completed" : "")
            ),
            element("h3", g.title),
            element("p", "Prize: " + g.prize, "giveaway-prize"),
            element("p",
                formatDate(g.startDate) + " – " + formatDate(g.endDate),
                "giveaway-date"
            )
        );

        if (g.description) {
            details.append(element("p", g.description, "giveaway-text"));
        }

        if (!completed && g.participationInstructions) {
            const rules = element("div", "", "giveaway-rule");
            rules.append(
                element("h4", "How to participate"),
                element("p", g.participationInstructions, "giveaway-text")
            );
            details.append(rules);
        }

        if (!completed) {
            const join = element("a", "How to enter", "button button-dark");
            join.href = "/giveaway.html?id=" + encodeURIComponent(g.giveawayId);
            details.append(join);
        }
        if (completed && g.winnerAnnouncement) {
            const safe = /^Winning entry reference: [0-9a-f-]{36}$/.test(g.winnerAnnouncement)
                ? g.winnerAnnouncement : "Giveaway completed. Contact the store for details.";
            details.append(element("div", "Winner Announcement\n" + safe, "giveaway-winner"));
        }

        card.append(details);
        return card;
    }

    async function loadGiveaways() {
        try {
            const response = await fetch("/api/giveaways", {
                headers: { Accept: "application/json" },
                cache: "no-store"
            });

            if (!response.ok) throw new Error("Unable to load giveaways.");

            const data = await response.json();
            if (!Array.isArray(data)) throw new Error("Invalid response.");

            const publicGiveaways = data.filter(g => g &&
                (g.status === "PUBLISHED" ||
                 (g.status === "COMPLETED" && g.winnerAnnouncement))
            );

            list.replaceChildren();

            if (!publicGiveaways.length) {
                showMessage(
                    "No active giveaways or winner announcements right now."
                );
                return;
            }

            for (const g of publicGiveaways) {
                list.append(createCard(g));
            }

            message.replaceChildren();

        } catch (error) {
            list.replaceChildren();
            showMessage(
                "Giveaways are temporarily unavailable. Please check again later."
            );
        }
    }

    void loadGiveaways();
})();
