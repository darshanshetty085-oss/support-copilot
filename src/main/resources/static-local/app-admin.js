/* Support Copilot local demo console - refunds and evaluation views */
(function () {
  "use strict";
  const { $, state, escapeHtml, formatDate, emptyState, toast, failToast, setBusy, api } = SC;

  function loadingRow(text) {
    return '<div class="loading-row"><span class="spinner" aria-hidden="true"></span>' + escapeHtml(text) + "</div>";
  }

  /* ---------- Refunds ---------- */
  let lastRefunds = [];

  function statusClass(status) {
    if (status === "PENDING" || status === "PROCESSING") return "warning";
    if (status === "APPROVED" || status === "READY") return "success";
    if (status === "REJECTED" || status === "FAILED") return "danger";
    return "neutral";
  }

  function renderRefunds(refunds) {
    const wrap = $("refundsList");
    if (!refunds || refunds.length === 0) {
      wrap.innerHTML = emptyState("No refund requests", "Refund requests created by the support agent appear here for approval.");
      return;
    }
    let html = "";
    for (const r of refunds) {
      const actions = r.status === "PENDING"
        ? '<div class="refund-actions">' +
            '<button type="button" class="btn btn-success btn-sm" data-action="approve" data-id="' + escapeHtml(r.id) + '">Approve</button>' +
            '<button type="button" class="btn btn-danger btn-sm" data-action="reject" data-id="' + escapeHtml(r.id) + '">Reject</button>' +
          "</div>"
        : "";
      const decision = r.status !== "PENDING"
        ? '<div class="refund-decision"><span>Decided by ' + escapeHtml(r.decidedBy || "-") +
          (r.decidedAt ? " \u00b7 " + escapeHtml(formatDate(r.decidedAt)) : "") + "</span>" +
          (r.decisionNote ? '<div class="decision-note">Note: ' + escapeHtml(r.decisionNote) + "</div>" : "") +
          "</div>"
        : "";
      html +=
        '<article class="refund-card" data-refund-id="' + escapeHtml(r.id) + '">' +
          '<div class="refund-top">' +
            '<div class="refund-title"><span class="refund-order">' + escapeHtml(r.orderNumber) + "</span>" +
            '<span class="pill ' + statusClass(r.status) + '">' + escapeHtml(r.status) + "</span></div>" +
            '<div class="refund-amount">' + escapeHtml(r.amount) + " " + escapeHtml(r.currency) + "</div>" +
          "</div>" +
          '<div class="refund-meta">' +
            '<div><span class="meta-label">Reason</span><span>' + escapeHtml(r.reason || "-") + "</span></div>" +
            '<div><span class="meta-label">Requested by</span><span>' + escapeHtml(r.requestedBy || "-") + "</span></div>" +
            '<div><span class="meta-label">Created</span><span>' + escapeHtml(formatDate(r.createdAt)) + "</span></div>" +
          "</div>" +
          decision + actions +
        "</article>";
    }
    wrap.innerHTML = html;
  }

  async function loadRefunds(opts) {
    opts = opts || {};
    const btn = $("loadRefundsBtn");
    const wrap = $("refundsList");
    if (!opts.silent) setBusy(btn, true, "Loading...");
    wrap.innerHTML = loadingRow("Loading refund requests...");
    const result = await api("GET", "/api/refunds");
    if (!opts.silent) setBusy(btn, false);
    if (result.sessionEnded) return;
    if (!result.ok) {
      wrap.innerHTML = emptyState("Could not load refunds", "Check the server, then click Load refunds again.");
      failToast(result, "Refunds not loaded");
      return;
    }
    const refunds = Array.isArray(result.data) ? result.data : [];
    lastRefunds = refunds;
    renderRefunds(refunds);
    if (!opts.silent) {
      if (refunds.length === 0) toast("No refund requests yet.", "info", "Refunds loaded");
      else toast("Loaded " + refunds.length + " refund request" + (refunds.length === 1 ? "" : "s") + ".", "success", "Refunds loaded");
    }
  }

  function refundConfirmHtml(refund, action) {
    const amount = escapeHtml(refund.amount) + " " + escapeHtml(refund.currency);
    const order = "<strong>" + escapeHtml(refund.orderNumber) + "</strong>";
    const note = $("refundNote").value.trim();
    const noteHtml = note ? "<br><br>Your decision note: <strong>" + escapeHtml(note) + "</strong>" : "";
    if (action === "approve") {
      return "Approve the refund of <strong>" + amount + "</strong> for order " + order + "? This action cannot be undone." + noteHtml;
    }
    return "Reject the refund request of <strong>" + amount + "</strong> for order " + order + "? This action cannot be undone." + noteHtml;
  }

  async function onRefundAction(btn) {
    if (state.refundBusy) return;
    const id = btn.dataset.id;
    const action = btn.dataset.action;
    const refund = lastRefunds.find((r) => r.id === id) || { orderNumber: "this order", amount: "", currency: "" };
    const approved = action === "approve";
    const ok = await SC.confirm({
      title: approved ? "Approve refund?" : "Reject refund?",
      html: refundConfirmHtml(refund, action),
      confirmLabel: approved ? "Approve refund" : "Reject refund",
      confirmClass: approved ? "btn-success" : "btn-danger-solid",
      cancelLabel: "Cancel"
    });
    if (!ok) {
      toast("No change was made.", "info", approved ? "Approve canceled" : "Reject canceled");
      return;
    }
    await decideRefund(id, action, btn);
  }

  async function decideRefund(id, action, btn) {
    if (state.refundBusy) return;
    state.refundBusy = true;
    const card = btn.closest(".refund-card");
    const buttons = card ? Array.from(card.querySelectorAll("button")) : [btn];
    buttons.forEach((b) => { if (b !== btn) b.disabled = true; });
    setBusy(btn, true, action === "approve" ? "Approving..." : "Rejecting...");
    const note = $("refundNote").value.trim();
    const result = await api("POST", "/api/refunds/" + encodeURIComponent(id) + "/" + action, note ? { note } : {});
    state.refundBusy = false;
    if (result.sessionEnded) return;
    if (!result.ok) {
      setBusy(btn, false);
      buttons.forEach((b) => { b.disabled = false; });
      failToast(result, action === "approve" ? "Approve failed" : "Reject failed");
      return;
    }
    toast("Refund for " + result.data.orderNumber + " is now " + result.data.status + ".", "success",
      action === "approve" ? "Refund approved" : "Refund rejected");
    await loadRefunds({ silent: true });
  }

  /* ---------- Evaluation ---------- */
  function setEvaluationAvailability(hasDocs) {
    const warn = $("evalWarning");
    const btn = $("evalBtn");
    if (hasDocs) {
      warn.classList.add("hidden");
      if (!btn.classList.contains("is-busy")) btn.disabled = false;
      btn.removeAttribute("title");
    } else {
      warn.classList.remove("hidden");
      if (!btn.classList.contains("is-busy")) btn.disabled = true;
      btn.setAttribute("title", "Upload a document first.");
    }
  }

  async function refreshEvaluationState() {
    const result = await api("GET", "/api/documents");
    if (result.sessionEnded || !result.ok) return;
    const docs = Array.isArray(result.data) ? result.data : [];
    setEvaluationAvailability(docs.length > 0);
  }

  function statCard(label, value, sub) {
    return '<div class="stat-card"><div class="stat-label">' + escapeHtml(label) +
      '</div><div class="stat-value">' + escapeHtml(value) +
      '</div><div class="stat-sub">' + escapeHtml(sub) + "</div></div>";
  }

  function percent(value) {
    return (Math.round(Number(value || 0) * 1000) / 10).toFixed(1) + "%";
  }

  function renderEvaluation(r) {
    state.lastEvaluation = r;
    $("evalEmpty").classList.add("hidden");
    $("evalResult").classList.remove("hidden");
    $("evalStats").innerHTML =
      statCard("Total questions", String(r.totalQuestions), "Questions in the sample set") +
      statCard("Retrieval hit rate", percent(r.retrievalHitRate), r.retrievalHits + " of " + r.totalQuestions + " found the expected file") +
      statCard("Citation accuracy", percent(r.citationAccuracy), r.validCitations + " of " + r.citations + " citations valid");
    const cases = Array.isArray(r.results) ? r.results : [];
    const rows = cases.map((c) => {
      const hit = c.retrievalHit
        ? '<span class="pill success">Hit</span>'
        : '<span class="pill danger">Miss</span>';
      const cit = !c.citations
        ? '<span class="pill neutral">None</span>'
        : '<span class="pill ' + (c.validCitations === c.citations ? "success" : "warning") + '">' +
          c.validCitations + " / " + c.citations + " valid</span>";
      return "<tr>" +
        "<td>" + escapeHtml(c.question) + "</td>" +
        '<td><code class="mono">' + escapeHtml(c.expectedFileName) + "</code></td>" +
        "<td>" + hit + "</td>" +
        "<td>" + cit + "</td>" +
        '<td><details class="answer-details"><summary>View answer</summary><p>' + escapeHtml(c.answer || "") + "</p></details></td>" +
        "</tr>";
    }).join("");
    $("evalTable").innerHTML = cases.length === 0
      ? emptyState("No results", "The evaluation set has no questions.")
      : '<div class="table-wrap"><table class="table"><thead><tr>' +
        "<th>Question</th><th>Expected file</th><th>Retrieval</th><th>Citations</th><th>Answer</th>" +
        "</tr></thead><tbody>" + rows + "</tbody></table></div>";
  }

  async function runEvaluation() {
    const btn = $("evalBtn");
    if (btn.classList.contains("is-busy")) return;
    setBusy(btn, true, "Running...");
    const result = await api("POST", "/api/evaluation/run");
    setBusy(btn, false);
    if (result.sessionEnded) return;
    if (!result.ok) {
      failToast(result, "Evaluation failed");
      return;
    }
    renderEvaluation(result.data);
    toast("Evaluation finished: " + result.data.totalQuestions + " questions checked.", "success", "Evaluation complete");
  }

  /* ---------- Evaluation export ---------- */
  function pad2(n) {
    return String(n).padStart(2, "0");
  }

  function exportStamp() {
    const d = new Date();
    return d.getFullYear() + pad2(d.getMonth() + 1) + pad2(d.getDate()) + "-" +
      pad2(d.getHours()) + pad2(d.getMinutes()) + pad2(d.getSeconds());
  }

  function csvCell(value) {
    const text = value === null || value === undefined ? "" : String(value);
    return '"' + text.replace(/"/g, '""') + '"';
  }

  function buildEvaluationCsv(r) {
    const cases = Array.isArray(r.results) ? r.results : [];
    const lines = [["question", "expectedFileName", "retrievalHit", "citations", "validCitations", "answer"].map(csvCell).join(",")];
    for (const c of cases) {
      lines.push([
        c.question, c.expectedFileName, c.retrievalHit ? "true" : "false",
        c.citations, c.validCitations, c.answer || ""
      ].map(csvCell).join(","));
    }
    /* The byte order mark helps Excel read UTF-8 text. */
    return "\ufeff" + lines.join("\r\n") + "\r\n";
  }

  function mdCell(value) {
    return String(value === null || value === undefined ? "" : value).replace(/\|/g, "\\|").replace(/\r?\n/g, "<br>");
  }

  function buildEvaluationMarkdown(r) {
    const cases = Array.isArray(r.results) ? r.results : [];
    const lines = [];
    lines.push("# Support Copilot evaluation report", "");
    lines.push("- Generated: " + new Date().toLocaleString());
    lines.push("", "## Summary", "");
    lines.push("| Metric | Value |", "| --- | --- |");
    lines.push("| Total questions | " + r.totalQuestions + " |");
    lines.push("| Retrieval hits | " + r.retrievalHits + " of " + r.totalQuestions + " (" + percent(r.retrievalHitRate) + ") |");
    lines.push("| Citation accuracy | " + r.validCitations + " of " + r.citations + " (" + percent(r.citationAccuracy) + ") |");
    lines.push("", "## Results", "");
    lines.push("| # | Question | Expected file | Retrieval | Citations | Answer |");
    lines.push("| --- | --- | --- | --- | --- | --- |");
    cases.forEach((c, i) => {
      lines.push("| " + (i + 1) + " | " + mdCell(c.question) + " | " + mdCell(c.expectedFileName) + " | " +
        (c.retrievalHit ? "Hit" : "Miss") + " | " + mdCell(c.validCitations + " / " + c.citations + " valid") + " | " +
        mdCell(c.answer || "") + " |");
    });
    lines.push("");
    return lines.join("\n");
  }

  function downloadFile(fileName, content, mime) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = fileName;
    a.style.display = "none";
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  function exportEvaluation(kind) {
    const r = state.lastEvaluation;
    if (!r) {
      toast("Run the evaluation first, then export the results.", "warning", "Nothing to export");
      return;
    }
    const stamp = exportStamp();
    if (kind === "json") {
      const fileName = "evaluation-report-" + stamp + ".json";
      downloadFile(fileName, JSON.stringify(r, null, 2) + "\n", "application/json");
      toast("Saved " + fileName + " to your downloads folder.", "success", "Report exported");
    } else if (kind === "csv") {
      const fileName = "evaluation-report-" + stamp + ".csv";
      downloadFile(fileName, buildEvaluationCsv(r), "text/csv;charset=utf-8");
      toast("Saved " + fileName + " to your downloads folder.", "success", "Report exported");
    } else {
      const fileName = "evaluation-report-" + stamp + ".md";
      downloadFile(fileName, buildEvaluationMarkdown(r), "text/markdown;charset=utf-8");
      toast("Saved " + fileName + " to your downloads folder.", "success", "Report exported");
    }
  }

  function wireAdminEvents() {
    $("loadRefundsBtn").addEventListener("click", () => loadRefunds());
    $("refundsList").addEventListener("click", (e) => {
      const btn = e.target.closest("button[data-action]");
      if (!btn || btn.disabled) return;
      onRefundAction(btn);
    });
    $("evalBtn").addEventListener("click", runEvaluation);
    $("exportJsonBtn").addEventListener("click", () => exportEvaluation("json"));
    $("exportCsvBtn").addEventListener("click", () => exportEvaluation("csv"));
    $("exportMdBtn").addEventListener("click", () => exportEvaluation("md"));
  }

  SC.loadRefunds = loadRefunds;
  SC.refreshEvaluationState = refreshEvaluationState;
  wireAdminEvents();
  SC.start();
})();
