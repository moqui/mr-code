// Contract: Desktop Electron client (packaging/mr-code/client/main.cjs and connect.js).
'use strict'
const assert = require('node:assert/strict')
const {step, source} = require('../journeys/support/journey.cjs')

step('cdsk1', 'Desktop client routes V2 descriptors with workbenchPath /agent-code/ to /agent-code/ and keeps sandboxed webPreferences', () => {
    const main = source('packaging/mr-code/client/main.cjs')
    assert.match(main, /sandbox:\s*true,\s*contextIsolation:\s*true,\s*nodeIntegration:\s*false/)
    assert.match(main, /descriptor\.workbenchPath === "\/agent-code\/"/)
    assert.match(main, /url\.origin \+ "\/agent-code\/"/)
    assert.match(main, /url\.protocol === "https:" && !url\.username && !url\.password/)
    assert.match(main, /"clipboard-sanitized-write"/)
})
