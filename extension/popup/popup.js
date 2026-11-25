const BASE_URL = "http://localhost:8080";

const ROUTES = {
  home: "/ext/home",
  profiles: "/ext/profiles",
  requests: "/ext/requests",
  account: "/ext/account",
};

const contentFrame = document.getElementById("content-frame");
const tabs = Array.from(document.querySelectorAll(".tab"));

function switchTab(tabName) {
  const route = ROUTES[tabName];
  if (!route) return;

  tabs.forEach((tab) => {
    tab.classList.toggle("active", tab.dataset.tab === tabName);
  });

  contentFrame.src = `${BASE_URL}${route}`;
}

tabs.forEach((tab) => {
  tab.addEventListener("click", () => switchTab(tab.dataset.tab));
});

window.addEventListener("message", (event) => {
  if (event.origin !== BASE_URL) return;

  const message = event.data;
  if (!message || message.type !== "bsb:navigate") return;

  switchTab(message.tab);
});

document.addEventListener("DOMContentLoaded", () => {
  switchTab("home");
});
