// The Node story journeys' helper.
// - step(id, title, fn, o) is one node:test test titled with its scenario step id.
// - JOURNEY_STEPS (comma-separated step ids) runs only those steps (test/run-journeys.sh --step, and each planted break).
// - o.expectFailure: the reason of a known release bug. The step must fail on the release: it passes as an expected
//   failure, with its reason in the report; when it starts to pass, it fails, so the bug's fix updates the journey.
// - source(path): a file of the released sources. CODE_SRC is the copy test/run-journeys.sh made (a planted break
//   changes it); files not in the copy come from the repository (CODE_ROOT).
'use strict'
const test = require('node:test')
const fs = require('node:fs')
const path = require('node:path')

const only = process.env.JOURNEY_STEPS ? new Set(process.env.JOURNEY_STEPS.split(',').map(s => s.trim()).filter(Boolean)) : null
const root = process.env.CODE_ROOT || path.resolve(__dirname, '../../..')
const copy = process.env.CODE_SRC || root

function source(file) {
    const p = path.join(copy, file)
    return fs.readFileSync(fs.existsSync(p) ? p : path.join(root, file), 'utf8')
}

function step(id, title, fn, o) {
    if (only && !only.has(id)) return
    const known = o && o.expectFailure
    test(id + ' ' + title + (known ? ' [expected failure: ' + known + ']' : ''), async t => {
        if (!known) return fn(t)
        let failure = null
        try { await fn(t) } catch (e) { failure = e }
        if (!failure) throw new Error(id + ' passes now: the release bug "' + known + '" looks fixed. Remove expectFailure.')
        t.diagnostic('expected failure ' + id + ': ' + known + ' (' + String(failure.message).split('\n')[0] + ')')
    })
}

module.exports = {step, source, root}
