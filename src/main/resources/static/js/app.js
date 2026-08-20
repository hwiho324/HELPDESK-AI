const $ = (selector) => document.querySelector(selector);

const elements = {
  form: $("#chatForm"),
  question: $("#question"),
  messages: $("#messages"),
  template: $("#messageTemplate"),
  username: $("#username"),
  password: $("#password"),
  sessionId: $("#sessionId"),
  send: $("#sendButton"),
  status: $("#connectionStatus"),
  newSession: $("#newSession"),
  loadHistory: $("#loadHistory")
};

const credentials = JSON.parse(sessionStorage.getItem("helpdesk.credentials") || "null");
if (credentials) {
  elements.username.value = credentials.username;
  elements.password.value = credentials.password;
}

elements.username.addEventListener("change", () => {
  elements.password.value = elements.username.value === "admin" ? "admin" : "password";
});

elements.question.addEventListener("input", () => {
  elements.question.style.height = "auto";
  elements.question.style.height = `${Math.min(elements.question.scrollHeight, 150)}px`;
});

elements.question.addEventListener("keydown", (event) => {
  if (event.isComposing || event.keyCode === 229) return;
  if (event.key === "Enter" && !event.shiftKey) {
    event.preventDefault();
    elements.form.requestSubmit();
  }
});

document.querySelectorAll("[data-prompt]").forEach((button) => {
  button.addEventListener("click", () => {
    elements.question.value = button.dataset.prompt;
    elements.question.dispatchEvent(new Event("input"));
    elements.question.focus();
  });
});

elements.newSession.addEventListener("click", () => {
  elements.sessionId.value = `demo-${crypto.randomUUID().slice(0, 8)}`;
  elements.messages.replaceChildren();
  appendMessage("assistant", "새로운 대화 세션을 시작했습니다.");
});

elements.loadHistory.addEventListener("click", loadHistory);
elements.form.addEventListener("submit", sendQuestion);

function authHeaders() {
  const username = elements.username.value.trim();
  const password = elements.password.value;
  sessionStorage.setItem("helpdesk.credentials", JSON.stringify({ username, password }));
  return {
    "Authorization": `Basic ${btoa(`${username}:${password}`)}`,
    "Content-Type": "application/json"
  };
}

async function sendQuestion(event) {
  event.preventDefault();
  const question = elements.question.value.trim();
  const sessionId = elements.sessionId.value.trim();
  if (!question || !sessionId || elements.send.disabled) return;

  appendMessage("user", question);
  const assistant = appendMessage("assistant", "", true);
  elements.question.value = "";
  elements.question.dispatchEvent(new Event("input"));
  setBusy(true, "응답 생성 중");

  try {
    const response = await fetch("/api/chat/stream", {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify({ question, sessionId })
    });
    await assertOk(response);
    await consumeSse(response, assistant);
    setStatus("완료", "");
  } catch (error) {
    assistant.querySelector(".message-text").textContent = error.message;
    setStatus("오류", "error");
  } finally {
    assistant.classList.remove("pending");
    setBusy(false);
    scrollToBottom();
  }
}

async function consumeSse(response, assistant) {
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  while (true) {
    const { value, done } = await reader.read();
    buffer += decoder.decode(value || new Uint8Array(), { stream: !done });
    buffer = buffer.replaceAll("\r\n", "\n");

    let boundary;
    while ((boundary = buffer.indexOf("\n\n")) >= 0) {
      const frame = buffer.slice(0, boundary);
      buffer = buffer.slice(boundary + 2);
      handleFrame(frame, assistant);
    }
    if (done) break;
  }
  if (buffer.trim()) handleFrame(buffer, assistant);
}

function handleFrame(frame, assistant) {
  let eventName = "message";
  const dataLines = [];
  frame.split("\n").forEach((line) => {
    if (line.startsWith("event:")) eventName = line.slice(6).trim();
    // Spring SSE는 토큰 앞 공백도 data 값에 그대로 담으므로 제거하지 않는다.
    if (line.startsWith("data:")) dataLines.push(line.slice(5));
  });
  if (!dataLines.length) return;

  const data = parseData(dataLines.join("\n"));
  if (eventName === "token") {
    const shouldStickToBottom = isNearBottom();
    assistant.querySelector(".message-text").textContent += String(data);
    if (shouldStickToBottom) scrollToBottom(true);
  } else if (eventName === "sources") {
    renderEvidence(assistant, data.sources || [], Boolean(data.toolUsed));
  } else if (eventName === "error") {
    throw new Error(data.message || "스트리밍 중 오류가 발생했습니다.");
  }
}

function parseData(raw) {
  try { return JSON.parse(raw); } catch { return raw; }
}

async function loadHistory() {
  setBusy(true, "기록 불러오는 중");
  try {
    const params = new URLSearchParams({ sessionId: elements.sessionId.value.trim() });
    const response = await fetch(`/api/chat/history?${params}`, { headers: authHeaders() });
    await assertOk(response);
    const history = await response.json();
    elements.messages.replaceChildren();
    if (!history.length) appendMessage("assistant", "이 세션에는 저장된 대화가 없습니다.");
    history.forEach((message) => appendMessage(
      message.role.toLowerCase() === "user" ? "user" : "assistant", message.text));
    setStatus("기록 로드 완료", "");
  } catch (error) {
    appendMessage("assistant", error.message);
    setStatus("오류", "error");
  } finally {
    setBusy(false);
  }
}

async function assertOk(response) {
  if (response.ok) return;
  let message = response.status === 401
    ? "계정 또는 비밀번호를 확인해 주세요."
    : `요청에 실패했습니다. (${response.status})`;
  try {
    const body = await response.json();
    if (body.message) message = body.message;
  } catch { /* 응답 본문이 JSON이 아니면 기본 메시지를 사용한다. */ }
  throw new Error(message);
}

function appendMessage(role, text, pending = false) {
  const shouldStickToBottom = isNearBottom();
  const message = elements.template.content.firstElementChild.cloneNode(true);
  message.classList.add(role);
  if (pending) message.classList.add("pending");
  message.querySelector(".avatar").textContent = role === "user" ? "ME" : "AI";
  message.querySelector(".message-text").textContent = text;
  elements.messages.append(message);
  if (shouldStickToBottom) scrollToBottom(true);
  return message;
}

function renderEvidence(message, sources, toolUsed) {
  const evidence = message.querySelector(".evidence");
  evidence.replaceChildren();
  sources.forEach((source) => {
    const chip = document.createElement("span");
    chip.textContent = `출처 · ${source.document} (${source.version})`;
    evidence.append(chip);
  });
  if (toolUsed) {
    const chip = document.createElement("span");
    chip.className = "tool-chip";
    chip.textContent = "실시간 Tool 사용";
    evidence.append(chip);
  }
  evidence.hidden = evidence.childElementCount === 0;
}

function setBusy(busy, label = "") {
  elements.send.disabled = busy;
  elements.loadHistory.disabled = busy;
  if (busy) setStatus(label, "busy");
}

function setStatus(text, className) {
  elements.status.textContent = text;
  elements.status.className = `connection-badge ${className}`.trim();
}

function isNearBottom() {
  const remaining = elements.messages.scrollHeight
    - elements.messages.scrollTop
    - elements.messages.clientHeight;
  return remaining < 80;
}

function scrollToBottom(force = false) {
  if (force || isNearBottom()) {
    elements.messages.scrollTop = elements.messages.scrollHeight;
  }
}
