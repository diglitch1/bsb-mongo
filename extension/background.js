const BASE_URL = "http://localhost:8080";

async function loadBlockingRules() {
  try {
    const response = await fetch(`${BASE_URL}/ext/api/blocking-rules`, {
      credentials: "include",
    });
    if (!response.ok || !response.headers.get("content-type")?.includes("application/json")) {
      return [];
    }
    return response.json();
  } catch {
    return [];
  }
}

function normalizeRedirect(url) {
  if (!url) {
    return null;
  }

  if (url.startsWith("http://") || url.startsWith("https://")) {
    return url;
  }

  return `https://${url}`;
}

function matchesRule(url, rule) {
  try {
    return new RegExp(rule.pattern).test(url);
  } catch {
    return false;
  }
}

function findRedirect(url, profiles) {
  for (const profile of profiles) {
    const rules = profile.rules || [];
    const isAllowed = rules.some((rule) => rule.type === "WhiteList" && matchesRule(url, rule));

    if (isAllowed) {
      continue;
    }

    const isBlocked = rules.some((rule) => rule.type === "BlackList" && matchesRule(url, rule));
    const redirect = normalizeRedirect(profile.redirect);

    if (isBlocked && redirect && !url.startsWith(redirect)) {
      return redirect;
    }
  }

  return null;
}

async function checkTab(tabId, url) {
  if (!url || !url.startsWith("http") || url.startsWith(BASE_URL)) {
    return;
  }

  const profiles = await loadBlockingRules();
  const redirect = findRedirect(url, profiles);

  if (redirect) {
    await browser.tabs.update(tabId, { url: redirect });
  }
}

browser.webNavigation.onCompleted.addListener((details) => {
  if (details.frameId !== 0) {
    return;
  }

  checkTab(details.tabId, details.url);
});
