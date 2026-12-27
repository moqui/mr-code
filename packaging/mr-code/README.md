# MR Code client release

Linux and Android open the existing MR Moqui Agent Code Workbench. The server must provide all three routes.

| Route                           | Use                                                                    |
| ------------------------------- | ---------------------------------------------------------------------- |
| `/.well-known/moqui/agent-code` | Check protocol 1, the environment ID and the native engine capability. |
| `/qapps/code`                   | Load the server's sign-in page and Workbench.                          |
| `/agentws`                      | Let the Workbench read threads and dispatch commands.                  |

Use a trusted HTTPS server with the Workbench installed. Grant users `AgentCodeUse`.
The descriptor alone does not prove that the server has the screen.
Desktop also accepts HTTP on loopback for development.
Sign in on the same origin. This build blocks redirects to other origins.

Enter the server address. Select **Continue to sign in**.
On Android, verify the host and environment ID before connecting.
A changed environment requires a new confirmation. The descriptor does not prove project access.
Use Ctrl+L on Linux or Back on Android to change servers.
The launcher remembers the server origin. The browser manages session cookies and web storage.
MR Moqui owns the application records. No local coding server starts.
The client does not import live databases or pairing credentials.

For temporary access, expand **Temporary access to an older node**.
Enter its web origin and select **Open older node**.
That action opens the node's own web client and uses its backend.
It requires a reachable web UI. It does not translate protocols or accept pairing links.
A failed Workbench connection never triggers this mode.

## Build

Install the workspace dependencies, Python 3.11+, ImageMagick, zip, JDK 17 and Android SDK 35 with build-tools 36.0.0.
Set ANDROID_HOME, MR_KEYSTORE and MR_PASSWORD_FILE. Keep signing files outside the checkout.
Use the release key with alias mr-code. Increase the Android version code for updates.
Use an empty output directory.

```sh
packaging/mr-code/build-release.sh
```

The build stages only the launcher files. It checks the desktop archive and signed APK with `verify.py`.
Use an Arch Linux host for the native package.

```sh
cd packaging/aur/mr-code-bin
makepkg --printsrcinfo > .SRCINFO
makepkg -s
```

Publish the exact files used to calculate the checksums before submitting the AUR package.

## Android project inspection

Use **Open project** in the top bar at any time. This stops a pending automatic connection.

- **Inspect a folder** opens the Android document picker. The app requests read access and never persists a grant.
  It lists up to 200 root entries and displays a plain-text README up to 16 KB.
  Select **Browse files** to open subfolders and read supported source files up to 64 KB. Each folder lists up to 200 entries.
  Counts exclude hidden files, common credential names and dependencies. Branch and local changes remain unverified.
- **Try an offline sample** previews a simulated failure, change and result. No commands run.
- **Import history** accepts a project-history.v1 JSON export up to 1 MB with stable source, project, thread and message IDs.
  Select one project. Review the filtered text before saving. The app skips settings, links, schedules and attachment bodies.
  Review each message for credentials. Automated filtering can miss secrets.
  The app encrypts the copy in device-private storage. Anyone with access to this unlocked app can read it.
  To resume an interruption, select the same export. The app checks the saved prefix and skips prior messages.
  The app rejects changed messages. It checkpoints every 50 messages. It limits the archive to 4 MB.
- **Read saved history** lets you open a project offline or remove its local copy.
  This format does not migrate a live database or update the server. A minimal example follows.

```json
{"format":"project-history.v1","sourceId":"local","projects":[{"id":"p1","name":"Demo","threads":[{"id":"t1","title":"Trial","messages":[{"id":"m1","role":"user","text":"Run a test","attachments":[]}]}]}]}
```

Test with `bash packaging/mr-code/test/check-preview.sh`. The script checks preview rules, Java compilation and connection validation.

## Diagnostic choices

The server leaves product analytics and relay tracing off unless the operator sets `T3CODE_TELEMETRY_ENABLED=true` and names the endpoint.
Product analytics also need `T3CODE_TELEMETRY_HOST` and `T3CODE_TELEMETRY_KEY`. There is no built-in ingest host or key.
Do Not Track and managed policy can disable sharing. Browser traces require a separate choice in OpenTelemetry export settings.
Permission ends on reload or a primary environment change. The browser does not save trace batches to session storage.
The native report editor has independent controls. It receives only fixed outcome codes from project inspection.
