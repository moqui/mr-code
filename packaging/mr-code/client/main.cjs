const { app, BrowserWindow, Menu, dialog, shell } = require("electron");
const fs = require("node:fs");
const { join } = require("node:path");
const { pathToFileURL } = require("node:url");
const destination = require("./connect.js");

const ALLOWED_PERMISSIONS = new Set([
  "clipboard-read",
  "clipboard-sanitized-write",
  "fullscreen",
  "notifications",
]);

function readVerified(file) {
  try {
    const data = JSON.parse(fs.readFileSync(file, "utf8"));
    if (
      data &&
      typeof data.url === "string" &&
      typeof data.environmentId === "string" &&
      destination(data.url, false) === data.url
    ) {
      return data;
    }
  } catch {}
  return null;
}

function writeVerified(file, data) {
  try {
    if (!data) fs.rmSync(file, { force: true });
    else fs.writeFileSync(file, JSON.stringify(data), { mode: 0o600 });
  } catch {}
}

function resolveTarget(address, descriptor) {
  const url = new URL(address);
  if (descriptor && descriptor.workbenchPath === "/agent-code/") {
    return url.origin + "/agent-code/";
  }
  return address;
}

function isSafeExternal(address) {
  try {
    const url = new URL(address);
    return url.protocol === "https:" && !url.username && !url.password;
  } catch {
    return false;
  }
}

app.setPath("userData", join(app.getPath("appData"), "mr-code-client"));
app.whenReady().then(() => {
  const verifiedFile = join(app.getPath("userData"), "verified.json");
  const win = new BrowserWindow({
    width: 1200,
    height: 820,
    title: "MR Code",
    backgroundColor: "#0c100e",
    icon: join(__dirname, "icon.png"),
    webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false },
  });
  const contents = win.webContents;
  const home = pathToFileURL(join(__dirname, "index.html")).href;
  let origin;
  let attempt = 0;

  const open = (forget = false) => {
    ++attempt;
    origin = undefined;
    if (forget) writeVerified(verifiedFile, null);
    win.loadURL(home);
  };

  async function verifyAndLoad(address, automatic) {
    const url = new URL(address);
    const current = ++attempt;
    let descriptor;
    try {
      const response = await fetch(url.origin + "/.well-known/moqui/agent-code", {
        redirect: "error",
        signal: AbortSignal.timeout(10000),
      });
      if (!response.ok) throw new Error();
      descriptor = await response.json();
      if (
        descriptor.protocol !== 1 ||
        typeof descriptor.environmentId !== "string" ||
        !/^[A-Za-z0-9_.:-]{1,160}$/.test(descriptor.environmentId) ||
        descriptor.capabilities?.moquiNativeEngine !== true
      ) {
        throw new Error();
      }
    } catch {
      if (!win.isDestroyed() && current === attempt) {
        dialog.showErrorBox(
          "Cannot connect",
          "Check the server address and make sure MR Moqui Agent Code is enabled.",
        );
      }
      return;
    }
    if (win.isDestroyed() || current !== attempt) return;
    const saved = readVerified(verifiedFile);
    const sameOrigin = saved && new URL(saved.url).origin === url.origin;
    if (automatic && sameOrigin && saved.environmentId !== descriptor.environmentId) {
      const choice = await dialog.showMessageBox(win, {
        type: "warning",
        title: "Environment changed",
        message: `${url.origin}\nEnvironment ${descriptor.environmentId}`,
        detail: "This server now reports a different environment id. Connect only if you expect this change.",
        buttons: ["Connect", "Cancel"],
        defaultId: 1,
        cancelId: 1,
      });
      if (win.isDestroyed() || current !== attempt || choice.response !== 0) {
        writeVerified(verifiedFile, null);
        return;
      }
    }
    const target = resolveTarget(address, descriptor);
    writeVerified(verifiedFile, { url: target, environmentId: descriptor.environmentId });
    origin = url.origin;
    win.loadURL(target).catch(() => {}); // did-fail-load reports the error.
  }

  contents.setWindowOpenHandler(({ url }) => {
    if (isSafeExternal(url)) shell.openExternal(url).catch(() => {});
    return { action: "deny" };
  });

  contents.session.setPermissionRequestHandler((webContents, permission, reply) => {
    try {
      const currentOrigin = origin && new URL(webContents.getURL()).origin;
      reply(Boolean(currentOrigin && currentOrigin === origin && ALLOWED_PERMISSIONS.has(permission)));
    } catch {
      reply(false);
    }
  });

  contents.on("will-navigate", async (event, address) => {
    let url;
    try {
      url = new URL(address);
    } catch {
      event.preventDefault();
      return;
    }
    if (origin) {
      if (url.origin !== origin) event.preventDefault();
      return;
    }
    event.preventDefault();
    const legacy = url.pathname === "/";
    if (contents.getURL() !== home || destination(address, legacy) !== address) return;
    if (legacy) {
      ++attempt;
      origin = url.origin;
      win.loadURL(address).catch(() => {});
      return;
    }
    await verifyAndLoad(address, false);
  });

  contents.on("will-redirect", (event, address) => {
    try {
      if (new URL(address).origin !== origin) event.preventDefault();
    } catch {
      event.preventDefault();
    }
  });

  contents.on("did-fail-load", (_, code, reason, address, main) => {
    if (main && code !== -3 && address !== home) {
      open(false);
      dialog.showErrorBox("Cannot open server", reason);
    }
  });

  Menu.setApplicationMenu(
    Menu.buildFromTemplate([
      {
        label: "MR Code",
        submenu: [
          { label: "Change server", accelerator: "Ctrl+L", click: () => open(true) },
          {
            label: "Back",
            accelerator: "Alt+Left",
            click: () => {
              if (origin && contents.navigationHistory.canGoBack()) contents.navigationHistory.goBack();
            },
          },
          {
            label: "Forward",
            accelerator: "Alt+Right",
            click: () => {
              if (origin && contents.navigationHistory.canGoForward()) contents.navigationHistory.goForward();
            },
          },
          { role: "reload" },
          { role: "quit" },
        ],
      },
      { role: "editMenu" },
      { role: "viewMenu" },
    ]),
  );

  open(false);
  const saved = readVerified(verifiedFile);
  if (saved) verifyAndLoad(saved.url, true);
});
app.on("window-all-closed", () => app.quit());
