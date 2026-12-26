"use strict";

const $ = id => document.getElementById(id);
const API = "/api/admin/giveaways";
const table = $("giveaway-table");
const form = $("giveaway-form");
const fieldNames = [
    "title", "prize", "startDate", "endDate", "description",
    "participationInstructions", "imageUrl", "status",
    "winnerAnnouncement"
];

let giveaways = [];
let editingId = null;
let busy = false;
let ready = false;

function notify(id, message, type = "") {
    $(id).textContent = message;
    $(id).className = "message" + (type ? " " + type : "");
}

function setBusy(value) {
    busy = value;
    $("add").disabled = busy || !ready;
    $("refresh").disabled = busy;
    $("logout").disabled = busy;
    $("cancel").disabled = busy;
    $("fields").disabled = busy || !ready;
    table.querySelectorAll("button").forEach(b => {
        b.disabled = busy || !ready;
    });
}

async function request(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        credentials: "same-origin",
        cache: "no-store",
        headers: { Accept: "application/json", ...options.headers }
    });

    if (response.status === 401 ||
        (response.redirected && new URL(response.url).pathname === "/login")) {
        location.assign("/admin/giveaways.html");
        throw new Error("Please sign in again.");
    }

    if (!response.ok) {
        const errors = {
            400: "Invalid details. Check dates, status, rules and image path.",
            403: "Access denied. Refresh and sign in again.",
            404: "Giveaway or API not found.",
            409: "This giveaway has entries or a winner. Its rules cannot be changed; complete the draw before archiving."
        };
        throw new Error(errors[response.status] ||
            "Request failed (HTTP " + response.status + ").");
    }

    return response.status === 204 ? null : response.json();
}

async function csrfHeaders() {
    const csrf = await request("/api/admin/csrf");
    if (!csrf || csrf.headerName !== "X-CSRF-TOKEN" || !csrf.token) {
        throw new Error("Security token unavailable.");
    }
    return { [csrf.headerName]: csrf.token };
}

async function write(method, url, data) {
    const headers = await csrfHeaders();
    const options = { method, headers };
    if (data !== undefined) {
        headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(data);
    }
    return request(url, options);
}

function element(tag, text = "", className = "") {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    return node;
}

function render() {
    table.replaceChildren();
    if (!giveaways.length) {
        const row = element("tr");
        const cell = element("td", "No giveaways added yet.");
        cell.colSpan = 6;
        row.append(cell);
        table.append(row);
        return;
    }

    for (const g of giveaways) {
        const row = element("tr");
        const status = element("td");
        const color = g.status === "PUBLISHED" ? "status-visible" :
            g.status === "COMPLETED" ? "status-demo" : "status-hidden";
        status.append(element("span", g.status === "DRAFT" && g.winnerAnnouncement ? "ARCHIVED" : g.status, "status " + color));

        const actions = element("div", "", "cell-actions");
        const edit = element("button", "Edit", "button secondary small");
        edit.type = "button";
        edit.addEventListener("click", () => openEditor(g));
        if (g.status !== "COMPLETED" && !g.winnerAnnouncement) actions.append(edit);
        const participants = element("a", "Participants / link", "button secondary small");
        participants.href = "./giveaway-participants.html?id=" + encodeURIComponent(g.giveawayId);
        actions.append(participants);

        if (g.status !== "DRAFT") {
            const hide = element("button", g.status === "COMPLETED" ? "Archive" : "Hide", "button danger small");
            hide.type = "button";
            hide.addEventListener("click", () => { void hideGiveaway(g); });
            actions.append(hide);
        }

        const actionCell = element("td");
        actionCell.append(actions);
        row.append(
            element("td", g.title), element("td", g.prize),
            element("td", g.startDate), element("td", g.endDate),
            status, actionCell
        );
        table.append(row);
    }
}

async function reload(success = "") {
    ready = false;
    setBusy(true);
    notify("message", "Loading giveaways...");
    try {
        const data = await request(API);
        if (!Array.isArray(data)) throw new Error("Unexpected API response.");
        giveaways = data;
        ready = true;
        render();
        notify("message", success, success ? "success" : "");
    } catch (error) {
        giveaways = [];
        table.replaceChildren();
        notify("message", error.message, "error");
    } finally {
        setBusy(false);
    }
}

function updateStatus() {
    const completed = $("status").value === "COMPLETED";
    $("winner-field").hidden = !completed;
    $("participationInstructions").required = $("status").value === "PUBLISHED";
}

function openEditor(g = null) {
    if (busy || !ready) return;
    editingId = g ? g.giveawayId : null;
    form.reset();

    for (const name of fieldNames) {
        $(name).value = g ? String(g[name] ?? "") : "";
    }

    $("status").value = g ? g.status : "DRAFT";
    $("status").disabled = !g;
    $("editor-title").textContent = g ? "Edit giveaway" : "Add giveaway";
    notify("form-message", "");
    updateStatus();
    $("editor").hidden = false;
    $("editor").scrollIntoView({ behavior: "smooth" });
    $("title").focus();
}

function closeEditor() {
    $("editor").hidden = true;
    editingId = null;
    form.reset();
}

function storeToday() {
    const parts = new Intl.DateTimeFormat("en-GB", {
        timeZone: "Asia/Kolkata",
        year: "numeric", month: "2-digit", day: "2-digit"
    }).formatToParts(new Date());
    const date = Object.fromEntries(parts.map(p => [p.type, p.value]));
    return date.year + "-" + date.month + "-" + date.day;
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    if (busy || !ready) return;

    const data = Object.fromEntries(
        fieldNames.map(name => [name, $(name).value.trim()])
    );
    if (editingId === null) data.status = "DRAFT";
    if (data.status !== "COMPLETED") data.winnerAnnouncement = "";

    if (!data.title || !data.prize || data.endDate < data.startDate ||
        (data.imageUrl && (!/^(?:\.\/)?IMAGES\/[A-Za-z0-9][A-Za-z0-9._-]*\.(jpg|jpeg|png|webp)$/i.test(data.imageUrl)
            || data.imageUrl.includes(".."))) ||
        (data.status === "PUBLISHED" &&
            (!data.participationInstructions || data.endDate < storeToday())) ||
        (data.status === "COMPLETED" && data.endDate > storeToday())) {
        notify("form-message", "Check the title, prize, dates, rules and image path.", "error");
        return;
    }

    if (data.status !== "DRAFT" &&
        !confirm("Save this public update? Verify the details before confirming.")) return;

    setBusy(true);
    try {
        const creating = editingId === null;
        await write(creating ? "POST" : "PUT",
            creating ? API : API + "/" + editingId, data);
        closeEditor();
        await reload("Giveaway saved.");
    } catch (error) {
        notify("form-message", error.message, "error");
    } finally {
        setBusy(false);
    }
});

async function hideGiveaway(g) {
    if (busy || !ready || !confirm("Hide or archive " + g.title + "? Entries and the winner stay in the database.")) return;
    setBusy(true);
    try {
        await write("DELETE", API + "/" + g.giveawayId);
        closeEditor();
        await reload("Giveaway hidden or archived. Records preserved.");
    } catch (error) {
        notify("message", error.message, "error");
    } finally {
        setBusy(false);
    }
}

$("status").addEventListener("change", updateStatus);
$("add").addEventListener("click", () => openEditor());
$("cancel").addEventListener("click", closeEditor);
$("refresh").addEventListener("click", () => {
    closeEditor();
    void reload();
});
$("logout").addEventListener("click", async () => {
    if (busy) return;
    setBusy(true);
    try {
        const response = await fetch("/logout", {
            method: "POST", headers: await csrfHeaders(),
            credentials: "same-origin", cache: "no-store"
        });
        if (!response.ok || !response.redirected ||
            new URL(response.url).pathname !== "/") {
            throw new Error("Unable to sign out. Please try again.");
        }
        location.replace("/");
    } catch (error) {
        notify("message", error.message, "error");
        setBusy(false);
    }
});

void reload();
