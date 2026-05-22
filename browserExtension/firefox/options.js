(async function () {
  const form = document.getElementById("settings-form");
  const saved = document.getElementById("saved");

  const status = await browser.runtime.sendMessage({ type: "GET_STATUS" });
  form.elements.serverUrl.value = status.serverUrl || "";
  form.elements.webAppUrl.value = status.webAppUrl || "";
  form.elements.addTarget.value = status.addTarget || "auto";

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const serverUrl = form.elements.serverUrl.value.trim().replace(/\/$/, "");
    const webAppUrl = form.elements.webAppUrl.value.trim().replace(/\/$/, "");
    const addTarget = form.elements.addTarget.value;
    await browser.runtime.sendMessage({
      type: "SET_SETTINGS",
      serverUrl,
      webAppUrl,
      addTarget,
    });
    saved.hidden = false;
    setTimeout(() => { saved.hidden = true; }, 1500);
  });
})();
