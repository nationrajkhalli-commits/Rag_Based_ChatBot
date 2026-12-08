const chatWindow = document.getElementById("chat-window");
const chatForm = document.getElementById("chat-form");
const userInput = document.getElementById("user-input");
const sendBtn = document.getElementById("send-btn");
const statusDot = document.getElementById("status-dot");
const statusText = document.getElementById("status-text");

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function appendMessage(text, isBot, sources) {
  const messageDiv = document.createElement("div");
  messageDiv.className = `message ${isBot ? "bot-message" : "user-message"}`;

  const timeStr = new Date().toLocaleTimeString([], {
    hour: "2-digit",
    minute: "2-digit",
  });

  let sourcesHtml = "";
  if (isBot && sources && sources.length) {
    const cards = sources
      .map((source) => {
        const score = Number(source.score).toFixed(3);
        return `<details class="source-card">
          <summary>${escapeHtml(source.title)} · ${escapeHtml(source.category)} · ${score}</summary>
          <pre>${escapeHtml(source.text)}</pre>
        </details>`;
      })
      .join("");
    sourcesHtml = `<div class="sources"><div class="sources-label">Retrieved context (top ${sources.length})</div>${cards}</div>`;
  }

  messageDiv.innerHTML = `
    <div class="avatar">${isBot ? "🤖" : "👤"}</div>
    <div class="message-content">
      <p>${escapeHtml(text)}</p>
      ${sourcesHtml}
      <span class="time">${timeStr}</span>
    </div>
  `;

  chatWindow.appendChild(messageDiv);
  chatWindow.scrollTop = chatWindow.scrollHeight;
}

function showTypingIndicator() {
  const indicatorDiv = document.createElement("div");
  indicatorDiv.className = "message bot-message typing-indicator-container";
  indicatorDiv.id = "typing-indicator";
  indicatorDiv.innerHTML = `
    <div class="avatar">🤖</div>
    <div class="message-content">
      <div class="typing-indicator">
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
      </div>
    </div>
  `;
  chatWindow.appendChild(indicatorDiv);
  chatWindow.scrollTop = chatWindow.scrollHeight;
}

function removeTypingIndicator() {
  const indicator = document.getElementById("typing-indicator");
  if (indicator) {
    indicator.remove();
  }
}

function setStatus(kind, text) {
  statusDot.className = "status-dot" + (kind ? " " + kind : "");
  statusText.textContent = text;
}

async function refreshStatus() {
  try {
    const response = await fetch("/api/status");
    const data = await response.json();
    if (data.ready) {
      setStatus("", "Online · " + data.productCount + " products");
      return true;
    }
    setStatus(data.message && data.message.indexOf("initializing") === -1 ? "error" : "pending", data.ready ? "Online" : "Indexing");
    if (!data.ready && data.message && data.message.indexOf("initializing") === -1) {
      statusText.textContent = "Index failed";
      statusText.title = data.message;
    }
    return false;
  } catch (error) {
    setStatus("pending", "Starting");
    return false;
  }
}

chatForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const message = userInput.value.trim();
  if (!message) {
    return;
  }

  appendMessage(message, false);
  userInput.value = "";
  sendBtn.disabled = true;
  showTypingIndicator();

  try {
    const response = await fetch("/api/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message: message }),
    });
    const data = await response.json();
    removeTypingIndicator();
    if (data.answer) {
      appendMessage(data.answer, true, data.sources || []);
    } else {
      appendMessage(data.error || "Sorry, something went wrong.", true);
    }
  } catch (error) {
    removeTypingIndicator();
    appendMessage("Sorry, something went wrong. Make sure the server is running.", true);
  } finally {
    sendBtn.disabled = false;
    userInput.focus();
  }
});

refreshStatus();
setInterval(refreshStatus, 2000);
