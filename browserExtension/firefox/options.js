(async function () {
  const form = document.getElementById("settings-form");
  const saved = document.getElementById("saved");

  const status = await browser.runtime.sendMessage({ type: "GET_STATUS" });
  form.elements.serverUrl.value = status.serverUrl || "";

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const url = form.elements.serverUrl.value.trim().replace(/\/$/, "");
    await browser.runtime.sendMessage({ type: "SET_SERVER_URL", serverUrl: url });
    saved.hidden = false;
    setTimeout(() => { saved.hidden = true; }, 1500);
  });
})();
