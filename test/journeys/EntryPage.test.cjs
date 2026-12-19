// Story journeys of the entry page (packaging/mr-code/client/index.html and connect.js), the first screen of MR Code
// on Android and Linux. The Android part of each step (the descriptor check and the WebView rules) is in the Java
// journeys of test/journeys (ConnectServer.java). Run: test/run-journeys.sh
'use strict'
const assert = require('node:assert/strict')
const {step} = require('./support/journey.cjs')
const {open} = require('./support/page.cjs')

const BAD = 'Use an HTTPS server address without credentials, tokens or extra paths.'

step('cin4o', 'Open MR Code: MR Code, Sign in to your server to open the Workbench., Server address and Continue to sign in', () => {
    const page = open({android: true})
    assert.match(page.text, /^MR Code Sign in to your server to open the Workbench\. Server address Continue to sign in /)
    assert.equal(page.input.placeholder, 'https://server.example.org')
    assert.equal(page.input.value, '')
})

step('ccn1a', 'example.org:8443 and Continue to sign in: the page goes to https://example.org:8443/qapps/code; the address is back next time', () => {
    const page = open({android: true})
    assert.equal(page.submit('example.org:8443'), 'https://example.org:8443/qapps/code')
    assert.equal(page.output.textContent, '')
    const again = open({android: true, storage: page.storage})
    assert.equal(again.input.value, 'https://example.org:8443')
})

step('ccn2b', 'http, credentials, a query, a fragment or another path: the address message and no navigation', () => {
    const page = open({android: true})
    for (const address of ['http://example.org', 'https://x:y@example.org', 'https://example.org/?token=x', 'https://example.org/#s', 'https://example.org/other']) {
        assert.equal(page.submit(address), undefined, address)
        assert.equal(page.output.textContent, BAD, address)
    }
    assert.equal(page.storage.getItem('server'), null)
})

step('ccn3l', 'http://127.0.0.1:8080: the Linux client opens it (the Android client refuses it: ConnectServer.java)', () => {
    const linux = open({android: false})
    assert.equal(linux.submit('http://127.0.0.1:8080'), 'http://127.0.0.1:8080/qapps/code')
    // The same page on Android also sends it on; MainActivity then refuses the non-HTTPS navigation, so nothing opens.
    assert.equal(open({android: true}).submit('http://127.0.0.1:8080'), 'http://127.0.0.1:8080/qapps/code')
})

step('ccnco', 'Temporary access to an older node: the note; Open older node goes to the node root and is not remembered', () => {
    const page = open({android: true})
    assert.match(page.text, /Temporary access to an older node Enter the node’s web address above\. This opens its own web client\. Its data stays on that node\. Open older node/)
    assert.equal(page.submit('old.example.org', true), 'https://old.example.org/')
    assert.equal(page.storage.getItem('server'), null)
})

step('cdo1o', 'The entry page has no Offline draft link: the draft opens from the top bar (connect.js still unhides a #draft link index.html no longer has)', () => {
    const page = open({android: true})
    assert.equal(page.ids.has('draft'), false)
    assert.doesNotMatch(page.text, /Offline draft|draft/i)
})
