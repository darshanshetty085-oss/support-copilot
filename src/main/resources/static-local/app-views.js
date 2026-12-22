/* Support Copilot local demo console - documents and chat views */
(function () {
  "use strict";
  const { $, state, escapeHtml, errorText, shortId, formatDate, formatBytes, emptyState, toast, failToast, setBusy, api } = SC;

  const TOOL_LABELS = {
    getOrderStatus: "Order lookup",
    requestRefund: "Refund request",
    createTicket: "Support ticket",
    searchKnowledgeBase: "Knowledge base"
  };
  const DOC_STATUS_CLASS = { READY: "success", PROCESSING: "warning", FAILED: "danger" };

  function loadingRow(text) {
    return '<div class="loading-row"><span class="spinner" aria-hidden="true"></span>' + escapeHtml(text) + "</div>";
  }

  /* ---------- Documents ---------- */
  function fileGlyph(fileName) {
    const parts = String(fileName || "").split(".");
    const ext = parts.length > 1 ? parts.pop() : "file";
    return ext.toUpperCase().slice(0, 4);
  }

  function renderDocuments(docs) {
    const wrap = $("docsList");
    if (!docs || docs.length === 0) {
      wrap.innerHTML = emptyState("No documents yet", "Upload a PDF, DOCX, TXT, MD or HTML file to add it to the knowledge base.");
      return;
    }
    let rows = "";
    for (const d of docs) {
      const statusClass = DOC_STATUS_CLASS[d.status] || "neutral";
      rows +=
        "<tr>" +
          '<td><div class="doc-name"><span class="file-icon" aria-hidden="true">' + escapeHtml(fileGlyph(d.fileName)) +
          "</span><span>" + escapeHtml(d.fileName) + "</span></div>" +
          (d.failureReason ? '<div class="cell-error">' + escapeHtml(d.failureReason) + "</div>" : "") + "</td>" +
          '<td><span class="pill ' + statusClass + '">' + escapeHtml(d.status) + "</span></td>" +
          '<td class="num">' + escapeHtml(d.chunkCount === null || d.chunkCount === undefined ? "-" : d.chunkCount) + "</td>" +
          "<td>" + escapeHtml(formatBytes(d.sizeBytes)) + "</td>" +
          "<td>" + escapeHtml(formatDate(d.createdAt)) + "</td>" +
          '<td><code class="mono" title="' + escapeHtml(d.id) + '">' + escapeHtml(shortId(d.id)) + "</code></td>" +
        "</tr>";
    }
    wrap.innerHTML = '<div class="table-wrap"><table class="table"><thead><tr>' +
      "<th>File</th><th>Status</th><th>Chunks</th><th>Size</th><th>Uploaded</th><th>ID</th>" +
      "</tr></thead><tbody>" + rows + "</tbody></table></div>";
  }

  async function loadDocuments(opts) {
    opts = opts || {};
    const btn = $("listDocsBtn");
    const wrap = $("docsList");
    if (!opts.silent) setBusy(btn, true, "Loading...");
    wrap.innerHTML = loadingRow("Loading documents...");
    const result = await api("GET", "/api/documents");
    if (!opts.silent) setBusy(btn, false);
    if (result.sessionEnded) return;
    if (!result.ok) {
      wrap.innerHTML = emptyState("Could not load documents", "Check the server, then click Reload documents again.");
      failToast(result, "Documents not loaded");
      return;
    }
    const docs = Array.isArray(result.data) ? result.data : [];
    renderDocuments(docs);
    if (!opts.silent) {
      if (docs.length === 0) toast("No documents yet. Upload a file to add one.", "info", "Documents loaded");
      else toast("Loaded " + docs.length + " document" + (docs.length === 1 ? "" : "s") + ".", "success", "Documents loaded");
    }
  }

  async function uploadDocument() {
    const input = $("file");
    const btn = $("uploadBtn");
    if (!input.files || input.files.length === 0) {
      toast("Choose a file first.", "warning", "No file selected");
      input.focus();
      return;
    }
    const file = input.files[0];
    setBusy(btn, true, "Uploading...");
    const form = new FormData();
    form.append("file", file);
    const result = await api("POST", "/api/documents", form, true);
    setBusy(btn, false);
    if (result.sessionEnded) return;
    if (!result.ok) {
      failToast(result, "Upload failed");
      return;
    }
    const d = result.data;
    const chunks = d.chunkCount || 0;
    toast(d.fileName + " uploaded with status " + d.status + " (" + chunks + " chunk" + (chunks === 1 ? "" : "s") + ").", "success", "Document uploaded");
    input.value = "";
    await loadDocuments({ silent: true });
    if (state.view === "evaluation" && SC.refreshEvaluationState) SC.refreshEvaluationState();
  }

  /* ---------- Chat helpers ---------- */
  const ICON_COPY = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>';
  const ICON_UP = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M7 10v12"/><path d="M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z"/></svg>';
  const ICON_DOWN = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M17 14V2"/><path d="M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z"/></svg>';

  function addMessageActions(el, withFeedback) {
    const body = el ? el.querySelector(".msg-body") : null;
    if (!body) return;
    let html = '<div class="msg-actions">' +
      '<button type="button" class="msg-action" data-msg-action="copy" title="Copy message">' + ICON_COPY + "<span>Copy</span></button>";
    if (withFeedback) {
      html += '<button type="button" class="msg-action" data-msg-action="up" title="Helpful" aria-label="Helpful answer" aria-pressed="false">' + ICON_UP + "</button>" +
        '<button type="button" class="msg-action down" data-msg-action="down" title="Not helpful" aria-label="Not a helpful answer" aria-pressed="false">' + ICON_DOWN + "</button>";
    }
    body.insertAdjacentHTML("beforeend", html + "</div>");
  }

  function userMessage(container, text) {
    const el = appendRaw(container, "user",
      '<div class="msg-body"><div class="msg-meta">You</div><div class="msg-bubble">' + escapeHtml(text) + "</div></div>");
    addMessageActions(el, false);
    return el;
  }

  function botMessage(container, innerHtml, meta, avatarText) {
    return appendRaw(container, "bot",
      '<div class="avatar" aria-hidden="true">' + escapeHtml(avatarText || "AI") + "</div>" +
      '<div class="msg-body"><div class="msg-meta">' + escapeHtml(meta || "Assistant") + "</div>" +
      '<div class="msg-bubble">' + innerHtml + "</div></div>");
  }

  async function copyToClipboard(text) {
    const value = String(text || "");
    if (!value) return false;
    try {
      if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(value);
        return true;
      }
    } catch (e) { /* fall back below */ }
    try {
      const ta = document.createElement("textarea");
      ta.value = value;
      ta.setAttribute("readonly", "");
      ta.style.position = "fixed";
      ta.style.top = "-1000px";
      ta.style.opacity = "0";
      document.body.appendChild(ta);
      ta.select();
      const ok = document.execCommand("copy");
      ta.remove();
      return ok;
    } catch (e) {
      return false;
    }
  }

  async function handleMessageAction(e) {
    const btn = e.target.closest("[data-msg-action]");
    if (!btn) return;
    const action = btn.dataset.msgAction;
    const msg = btn.closest(".msg");
    const bubble = msg ? msg.querySelector(".msg-bubble") : null;
    if (action === "copy") {
      const text = bubble ? bubble.innerText.trim() : "";
      const ok = await copyToClipboard(text);
      if (!ok) {
        toast("Copy failed. Select the text and copy it manually.", "warning", "Not copied");
        return;
      }
      btn.classList.add("active");
      const label = btn.querySelector("span");
      if (label) label.textContent = "Copied";
      clearTimeout(btn._copyTimer);
      btn._copyTimer = setTimeout(() => {
        btn.classList.remove("active");
        if (label) label.textContent = "Copy";
      }, 1800);
      toast("Message copied to the clipboard.", "success", "Copied");
      return;
    }
    if (action === "up" || action === "down") {
      const actions = btn.closest(".msg-actions");
      if (!actions) return;
      const already = btn.classList.contains("active");
      actions.querySelectorAll('[data-msg-action="up"], [data-msg-action="down"]').forEach((b) => {
        b.classList.remove("active");
        b.setAttribute("aria-pressed", "false");
      });
      if (already) return;
      btn.classList.add("active");
      btn.setAttribute("aria-pressed", "true");
      toast("Thanks for the feedback. The rating stays on this page only.", "info", "Feedback");
    }
  }

  function appendRaw(container, role, innerHtml) {
    const empty = container.querySelector(".chat-empty");
    if (empty) empty.remove();
    const el = document.createElement("div");
    el.className = "msg msg-" + role;
    el.innerHTML = innerHtml;
    container.appendChild(el);
    container.scrollTop = container.scrollHeight;
    return el;
  }

  function typingHtml(text) {
    return '<div class="typing" role="status" aria-label="' + escapeHtml(text || "Loading") + '"><span></span><span></span><span></span></div>';
  }

  function formatAgentAnswer(answer) {
    const parts = String(answer === null || answer === undefined ? "" : answer).split(/\n\n+/);
    return parts.map((part) => {
      const m = part.match(/^([A-Za-z][A-Za-z0-9_]*): (".*")$/s);
      if (m) {
        try {
          const decoded = JSON.parse(m[2]);
          const text = typeof decoded === "string" ? decoded : JSON.stringify(decoded, null, 2);
          const name = TOOL_LABELS[m[1]] ? TOOL_LABELS[m[1]] + " \u00b7 " + m[1] : m[1];
          return '<div class="tool-result"><div class="tool-name">' + escapeHtml(name) +
            '</div><div class="tool-text">' + escapeHtml(text) + "</div></div>";
        } catch (e) { /* not a tool result, show as plain text */ }
      }
      return "<p>" + escapeHtml(part).replace(/\n/g, "<br>") + "</p>";
    }).join("");
  }

  function formatChatAnswer(data) {
    const answer = escapeHtml(data.answer || "").replace(/\n/g, "<br>");
    let html = "<p>" + answer + "</p>";
    const sources = Array.isArray(data.sources) ? data.sources : [];
    if (sources.length === 0) {
      html += '<p class="muted-note">No sources found. Upload a document in the Documents view first.</p>';
      return html;
    }
    html += '<div class="sources"><div class="sources-title">Sources</div>';
    for (const s of sources) {
      html +=
        '<div class="source-card"><div class="source-head">' +
          '<span class="ref-badge">[' + escapeHtml(s.reference) + "]</span>" +
          '<span class="source-file">' + escapeHtml(s.fileName) + "</span>" +
          '<span class="source-meta">chunk ' + escapeHtml(s.chunkIndex) + " \u00b7 score " + Number(s.score).toFixed(3) + "</span>" +
        "</div>" +
        '<div class="source-snippet">' + escapeHtml(s.snippet) + "</div></div>";
    }
    html += "</div>";
    return html;
  }

  /* ---------- Agent chat ---------- */
  function setAgentBusy(busy) {
    state.agentBusy = busy;
    setBusy($("askAgentBtn"), busy, "Thinking...");
    document.querySelectorAll("#agentChips .chip").forEach((c) => { c.disabled = busy; });
  }

  async function sendAgent(rawQuestion) {
    if (state.agentBusy) return;
    const input = $("agentQuestion");
    const question = String(rawQuestion === undefined || rawQuestion === null ? input.value : rawQuestion).trim();
    if (!question) {
      toast("Type a question first, or pick a quick action.", "warning", "Empty question");
      input.focus();
      return;
    }
    const box = $("agentMessages");
    userMessage(box, question);
    input.value = "";
    setAgentBusy(true);
    const pending = botMessage(box, typingHtml("Agent is working"), "Support agent");
    const result = await api("POST", "/api/agent/chat", { question });
    if (result.sessionEnded) { setAgentBusy(false); return; }
    pending.remove();
    if (!result.ok) {
      setAgentBusy(false);
      failToast(result, "Agent chat failed");
      addMessageActions(botMessage(box, '<p class="msg-error">' + escapeHtml(errorText(result)) + "</p>", "Support agent"), false);
      input.value = question;
      return;
    }
    setAgentBusy(false);
    const answer = formatAgentAnswer(result.data.answer);
    const foot = result.data.conversationId
      ? '<div class="msg-foot">Conversation ' + escapeHtml(shortId(result.data.conversationId)) + "</div>" : "";
    addMessageActions(botMessage(box, answer + foot, "Support agent"), true);
  }

  /* ---------- Document chat ---------- */
  async function sendDocQuestion() {
    if (state.chatBusy) return;
    const input = $("question");
    const question = input.value.trim();
    if (!question) {
      toast("Type a question first.", "warning", "Empty question");
      input.focus();
      return;
    }
    const box = $("chatMessages");
    userMessage(box, question);
    input.value = "";
    state.chatBusy = true;
    setBusy($("askBtn"), true, "Thinking...");
    const pending = botMessage(box, typingHtml("Assistant is answering"), "Assistant");
    const result = await api("POST", "/api/chat", { question });
    setBusy($("askBtn"), false);
    state.chatBusy = false;
    if (result.sessionEnded) return;
    pending.remove();
    if (!result.ok) {
      failToast(result, "Chat failed");
      addMessageActions(botMessage(box, '<p class="msg-error">' + escapeHtml(errorText(result)) + "</p>", "Assistant"), false);
      input.value = question;
      return;
    }
    addMessageActions(botMessage(box, formatChatAnswer(result.data), "Assistant"), true);
  }

  function wireChatEvents() {
    $("uploadBtn").addEventListener("click", uploadDocument);
    $("listDocsBtn").addEventListener("click", () => loadDocuments());
    $("askAgentBtn").addEventListener("click", () => sendAgent());
    $("agentChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip || chip.disabled) return;
      sendAgent(chip.dataset.text || "");
    });
    $("askBtn").addEventListener("click", sendDocQuestion);
    ["agentMessages", "chatMessages"].forEach((id) => {
      $(id).addEventListener("click", handleMessageAction);
    });
  }

  SC.loadDocuments = loadDocuments;
  SC.sendAgent = sendAgent;
  SC.sendDocQuestion = sendDocQuestion;
  wireChatEvents();
})();
