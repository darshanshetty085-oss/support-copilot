/* Support Copilot local demo console - core helpers, session, shell, navigation */
(function () {
  "use strict";

  const $ = (id) => document.getElementById(id);

  const state = {
    token: localStorage.getItem("sc_token") || "",
    user: null,
    view: "documents",
    agentBusy: false,
    chatBusy: false,
    refundBusy: false,
    lastEvaluation: null
  };

  const VIEW_META = {
    documents: { title: "Documents", subtitle: "Upload company files and add them to the knowledge base." },
    agent: { title: "Agent Chat", subtitle: "Ask the support agent. It can look up orders, create tickets, request refunds and search the knowledge base." },
    chat: { title: "Document Chat", subtitle: "Ask questions and get answers with sources from your uploaded documents." },
    refunds: { title: "Refunds", subtitle: "Review refund requests and approve or reject them." },
    evaluation: { title: "Evaluation", subtitle: "Measure retrieval hit rate and citation accuracy on the sample questions." }
  };

  const initial = {};
  let unauthorizedNotified = false;

  function escapeHtml(value) {
    return String(value === null || value === undefined ? "" : value)
      .replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  }

  function shortId(value) {
    return String(value || "").slice(0, 8);
  }

  function formatDate(value) {
    if (!value) return "-";
    const d = new Date(value);
    if (isNaN(d.getTime())) return String(value);
    return d.toLocaleString(undefined, { year: "numeric", month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" });
  }

  function formatBytes(value) {
    const n = Number(value);
    if (!isFinite(n) || n < 0) return "-";
    if (n < 1024) return n + " B";
    if (n < 1024 * 1024) return (n / 1024).toFixed(1) + " KB";
    return (n / (1024 * 1024)).toFixed(2) + " MB";
  }

  function emptyState(title, text) {
    return '<div class="empty-state"><div class="empty-title">' + escapeHtml(title) +
      '</div><div class="empty-text">' + escapeHtml(text) + "</div></div>";
  }

  function errorText(result) {
    const d = result ? result.data : null;
    if (d && typeof d === "object") {
      if (d.message) return d.message;
      if (d.detail) return d.detail;
      if (d.error) return d.error;
      if (d.title) return d.title;
    }
    if (typeof d === "string" && d.trim() && d.length < 300 && d.trim().charAt(0) !== "<") return d.trim();
    switch (result ? result.status : 0) {
      case 0: return "Could not reach the server. Make sure the app is running.";
      case 400: return "The request is not valid. Check the input values.";
      case 401: return "Your session expired. Log in again.";
      case 403: return "You do not have permission for this action. Try the ADMIN demo login.";
      case 404: return "The item was not found.";
      case 413: return "The file is too large. The maximum size is 10 MB.";
      case 415: return "This file type is not supported. Use pdf, docx, txt, md or html.";
      case 500: return "The server hit an error. Check the app logs.";
      default: return "Request failed with status " + result.status + ".";
    }
  }

  /* ---------- Toasts ---------- */
  function toast(message, type, title) {
    type = type || "info";
    const stack = $("toasts");
    if (!stack) return;
    const icons = { success: "\u2713", error: "\u2715", warning: "!", info: "i" };
    const el = document.createElement("div");
    el.className = "toast " + type;
    el.setAttribute("role", type === "error" || type === "warning" ? "alert" : "status");
    el.innerHTML =
      '<span class="toast-icon" aria-hidden="true">' + (icons[type] || icons.info) + "</span>" +
      '<div class="toast-body">' +
        (title ? '<div class="toast-title">' + escapeHtml(title) + "</div>" : "") +
        '<div class="toast-msg">' + escapeHtml(message) + "</div>" +
      "</div>" +
      '<button type="button" class="toast-close" aria-label="Dismiss notification">&times;</button>';
    const remove = () => {
      if (!el.isConnected) return;
      el.classList.add("leaving");
      setTimeout(() => el.remove(), 200);
    };
    el.querySelector(".toast-close").addEventListener("click", remove);
    stack.appendChild(el);
    setTimeout(remove, type === "error" ? 6500 : 4500);
  }

  function failToast(result, title) {
    if (result && result.sessionEnded) return;
    toast(errorText(result), "error", title);
  }

  /* ---------- Busy state ---------- */
  function setBusy(btn, busy, label) {
    if (!btn) return;
    if (busy) {
      if (btn.dataset.originalHtml === undefined) btn.dataset.originalHtml = btn.innerHTML;
      btn.disabled = true;
      btn.classList.add("is-busy");
      btn.innerHTML = '<span class="spinner" aria-hidden="true"></span><span>' + escapeHtml(label || "Loading...") + "</span>";
    } else {
      btn.disabled = false;
      btn.classList.remove("is-busy");
      if (btn.dataset.originalHtml !== undefined) {
        btn.innerHTML = btn.dataset.originalHtml;
        delete btn.dataset.originalHtml;
      }
    }
  }

  /* ---------- Confirmation modal ---------- */
  let confirmResolver = null;
  let confirmLastFocus = null;

  function openConfirm(opts) {
    opts = opts || {};
    return new Promise((resolve) => {
      if (confirmResolver) {
        const old = confirmResolver;
        confirmResolver = null;
        old(false);
      }
      confirmResolver = resolve;
      confirmLastFocus = document.activeElement;
      $("confirmTitle").textContent = opts.title || "Confirm action";
      $("confirmMessage").innerHTML = opts.html || escapeHtml(opts.message || "");
      const okBtn = $("confirmOkBtn");
      okBtn.textContent = opts.confirmLabel || "Confirm";
      okBtn.className = "btn " + (opts.confirmClass || "btn-primary");
      $("confirmCancelBtn").textContent = opts.cancelLabel || "Cancel";
      $("confirmModal").classList.remove("hidden");
      document.body.classList.add("modal-open");
      okBtn.focus();
    });
  }

  function closeConfirm(result) {
    const resolver = confirmResolver;
    confirmResolver = null;
    const modal = $("confirmModal");
    if (modal) modal.classList.add("hidden");
    document.body.classList.remove("modal-open");
    const focusEl = confirmLastFocus;
    confirmLastFocus = null;
    if (focusEl && focusEl.isConnected && typeof focusEl.focus === "function") focusEl.focus();
    if (resolver) resolver(!!result);
  }

  /* ---------- API ---------- */
  async function api(method, path, body, isForm, opts) {
    opts = opts || {};
    const headers = {};
    if (state.token) headers["Authorization"] = "Bearer " + state.token;
    let payload;
    if (body !== undefined) {
      if (isForm) {
        payload = body;
      } else {
        headers["Content-Type"] = "application/json";
        payload = JSON.stringify(body);
      }
    }
    let res;
    try {
      res = await fetch(path, { method, headers, body: payload });
    } catch (e) {
      return { ok: false, status: 0, data: { message: "Could not reach the server. Make sure the app is running." } };
    }
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (e) { data = text; }
    let sessionEnded = false;
    if (res.status === 401 && !opts.skipAuth) {
      handleUnauthorized();
      sessionEnded = true;
    }
    return { ok: res.ok, status: res.status, data, sessionEnded };
  }

  /* ---------- Session and views ---------- */
  function saveSession(auth) {
    state.token = auth.token;
    state.user = auth;
    localStorage.setItem("sc_token", auth.token);
    localStorage.setItem("sc_user", JSON.stringify(auth));
  }

  function clearSession() {
    state.token = "";
    state.user = null;
    localStorage.removeItem("sc_token");
    localStorage.removeItem("sc_user");
  }

  function showLoginAlert(message) {
    $("loginAlertText").textContent = message;
    $("loginAlert").classList.remove("hidden");
  }

  function hideLoginAlert() {
    $("loginAlert").classList.add("hidden");
    $("loginAlertText").textContent = "";
  }

  function showLogin() {
    $("appView").classList.add("hidden");
    $("loginView").classList.remove("hidden");
    hideLoginAlert();
  }

  function resetSessionUi() {
    ["docsList", "agentMessages", "chatMessages", "refundsList"].forEach((id) => {
      $(id).innerHTML = initial[id];
    });
    $("file").value = "";
    $("agentQuestion").value = $("agentQuestion").defaultValue;
    $("question").value = $("question").defaultValue;
    $("refundNote").value = "";
    state.lastEvaluation = null;
    closeConfirm(false);
    $("evalResult").classList.add("hidden");
    $("evalTable").innerHTML = "";
    $("evalStats").innerHTML = "";
    $("evalEmpty").classList.remove("hidden");
    $("evalWarning").classList.add("hidden");
    $("evalBtn").disabled = false;
    $("evalBtn").removeAttribute("title");
    document.querySelectorAll("#agentChips .chip").forEach((c) => { c.disabled = false; });
    state.agentBusy = false;
    state.chatBusy = false;
    state.refundBusy = false;
  }

  function switchView(name) {
    if (!VIEW_META[name]) name = "documents";
    state.view = name;
    document.querySelectorAll(".nav-item").forEach((btn) => {
      const active = btn.dataset.view === name;
      btn.classList.toggle("active", active);
      if (active) btn.setAttribute("aria-current", "page"); else btn.removeAttribute("aria-current");
    });
    document.querySelectorAll(".view").forEach((v) => v.classList.toggle("active", v.id === "view-" + name));
    $("viewTitle").textContent = VIEW_META[name].title;
    $("viewSubtitle").textContent = VIEW_META[name].subtitle;
    window.scrollTo(0, 0);
    if (name === "documents" && SC.loadDocuments) SC.loadDocuments({ silent: true });
    if (name === "refunds" && SC.loadRefunds) SC.loadRefunds({ silent: true });
    if (name === "evaluation" && SC.refreshEvaluationState) SC.refreshEvaluationState();
  }

  function showApp(user) {
    $("loginView").classList.add("hidden");
    const app = $("appView");
    app.classList.remove("hidden");
    app.classList.remove("shell-enter");
    void app.offsetWidth;
    app.classList.add("shell-enter");
    const displayName = user.displayName || user.email || "User";
    $("userAvatar").textContent = displayName.trim().charAt(0).toUpperCase() || "U";
    $("userName").textContent = displayName;
    $("userBadge").textContent = user.email + " (" + user.role + ") \u00b7 " + user.tenantId;
    switchView("documents");
  }

  function handleUnauthorized() {
    if (!state.token) return;
    clearSession();
    resetSessionUi();
    showLogin();
    showLoginAlert("Your session expired. Log in again.");
    if (!unauthorizedNotified) {
      unauthorizedNotified = true;
      toast("Your session expired. Log in again.", "warning", "Session ended");
      setTimeout(() => { unauthorizedNotified = false; }, 1500);
    }
  }

  async function handleLogin(event) {
    if (event) event.preventDefault();
    const btn = $("loginBtn");
    if (btn.classList.contains("is-busy")) return;
    hideLoginAlert();
    const email = $("email").value.trim();
    const password = $("password").value;
    if (!email || !password) {
      showLoginAlert("Enter your email and password.");
      toast("Enter your email and password.", "warning", "Missing details");
      return;
    }
    setBusy(btn, true, "Signing in...");
    const result = await api("POST", "/api/auth/login", { email, password }, false, { skipAuth: true });
    setBusy(btn, false);
    if (!result.ok) {
      const msg = errorText(result);
      showLoginAlert(msg);
      toast(msg, "error", "Login failed");
      return;
    }
    saveSession(result.data);
    resetSessionUi();
    showApp(result.data);
    toast("Logged in as " + result.data.email + " (" + result.data.role + ").", "success", "Welcome");
  }

  function logout() {
    const wasLoggedIn = !!state.token;
    clearSession();
    resetSessionUi();
    showLogin();
    if (wasLoggedIn) toast("You are logged out.", "info", "Signed out");
  }

  function wireCoreEvents() {
    ["docsList", "agentMessages", "chatMessages", "refundsList"].forEach((id) => {
      initial[id] = $(id).innerHTML;
    });
    $("loginForm").addEventListener("submit", handleLogin);
    $("logoutBtn").addEventListener("click", logout);
    document.querySelector(".nav").addEventListener("click", (e) => {
      const item = e.target.closest(".nav-item");
      if (item && item.dataset.view) switchView(item.dataset.view);
    });
    document.addEventListener("click", (e) => {
      const go = e.target.closest("[data-goto]");
      if (go) switchView(go.dataset.goto);
    });
    $("confirmOkBtn").addEventListener("click", () => closeConfirm(true));
    $("confirmCancelBtn").addEventListener("click", () => closeConfirm(false));
    $("confirmModal").addEventListener("mousedown", (e) => {
      if (e.target === $("confirmModal")) closeConfirm(false);
    });
    document.addEventListener("keydown", (e) => {
      const modal = $("confirmModal");
      if (e.key === "Escape" && modal && !modal.classList.contains("hidden")) {
        e.preventDefault();
        closeConfirm(false);
      }
    });
    ["agentQuestion", "question"].forEach((id) => {
      $(id).addEventListener("keydown", (e) => {
        if (e.key !== "Enter" || e.isComposing) return;
        /* Shift + Enter keeps the default newline behavior. Enter and Ctrl/Cmd + Enter send. */
        if (e.shiftKey && !(e.ctrlKey || e.metaKey)) return;
        e.preventDefault();
        if (id === "agentQuestion") { if (SC.sendAgent) SC.sendAgent(); }
        else { if (SC.sendDocQuestion) SC.sendDocQuestion(); }
      });
    });
  }

  function start() {
    wireCoreEvents();
    const saved = localStorage.getItem("sc_user");
    if (state.token && saved) {
      try {
        const user = JSON.parse(saved);
        if (user && user.email) {
          state.user = user;
          showApp(user);
          return;
        }
      } catch (e) { /* fall through to login */ }
      clearSession();
    }
    showLogin();
  }

  const SC = {
    $, state, escapeHtml, shortId, formatDate, formatBytes, emptyState, errorText,
    toast, failToast, setBusy, api, confirm: openConfirm, closeConfirm,
    showLoginAlert, hideLoginAlert, showLogin, showApp,
    switchView, resetSessionUi, handleUnauthorized, start
  };
  window.SC = SC;
})();
