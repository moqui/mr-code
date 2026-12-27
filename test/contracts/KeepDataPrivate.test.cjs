// Contract: what usage data the server sends by default (story KeepDataPrivate, apps/server/src/telemetry).
// The server is not started: these steps read the released telemetry sources. Run: test/run-journeys.sh
'use strict'
const assert = require('node:assert/strict')
const {execFileSync} = require('node:child_process')
const {step, source, root} = require('../journeys/support/journey.cjs')

const ANALYTICS = 'apps/server/src/telemetry/AnalyticsService.ts'

step('ckp1d', 'Default settings: product usage data is off unless T3CODE_TELEMETRY_ENABLED turns it on', () => {
    const s = source(ANALYTICS)
    assert.match(s, /const enabledByDefault = false;/)
    assert.match(s, /enabled: Config\.Boolean\("T3CODE_TELEMETRY_ENABLED"\)\.pipe\(Config\.option\)/)
})

function builtInTargets() {
    const s = source(ANALYTICS)
    const found = []
    for (const name of ['T3CODE_TELEMETRY_KEY', 'T3CODE_TELEMETRY_HOST']) {
        const m = s.match(new RegExp('Config\\.String\\("' + name + '"\\)\\.pipe\\(\\s*Config\\.withDefault\\(("[^"]*")\\)'))
        if (m) found.push(name + ' defaults to ' + m[1])
    }
    const files = execFileSync('git', ['ls-files', '--', 'apps/server/src', 'apps/web/src', 'apps/desktop/src', 'packages/shared/src'], {cwd: root, encoding: 'utf8'})
        .split('\n').filter(f => /\.(ts|tsx|js|mjs|cjs)$/.test(f) && !/\.test\./.test(f))
    for (const f of files) if (/ingest\.t3\.codes|["'`]phc_[A-Za-z0-9]{20,}/.test(source(f))) found.push(f + ' names a third-party ingest')
    return found
}

const BUILT_IN = 'the release has a built-in third-party ingest host and key (T3CODE_TELEMETRY_HOST, T3CODE_TELEMETRY_KEY); open PR #10 removes them'

step('ckp6n', 'Telemetry on with no host or key: no usage event goes anywhere (no built-in ingest host or key)', () => {
    assert.deepEqual(builtInTargets(), [])
}, {expectFailure: BUILT_IN})

step('cmrbp', 'Default server settings: no request can reach a third-party analytics host (no host or key is built in)', () => {
    assert.deepEqual(builtInTargets(), [])
}, {expectFailure: BUILT_IN})
