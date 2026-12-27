// Contract: what the Android client may do on the phone (packaging/mr-code/client/AndroidManifest.xml and the
// WebView set-up of MainActivity.java). Run: test/run-journeys.sh
'use strict'
const assert = require('node:assert/strict')
const {step, source} = require('../journeys/support/journey.cjs')

const manifest = () => source('packaging/mr-code/client/AndroidManifest.xml')

step('cin1g', 'The app asks only for INTERNET, sends no clear text and keeps no backup', () => {
    const m = manifest()
    assert.deepEqual([...m.matchAll(/<uses-permission android:name="([^"]+)"/g)].map(x => x[1]), ['android.permission.INTERNET'])
    assert.match(m, /android:usesCleartextTraffic="false"/)
    assert.match(m, /android:allowBackup="false"/)
})

step('cfa7n', 'No system notification from the Workbench in MR Code: no notification permission and no WebChromeClient for the Notification API', () => {
    assert.doesNotMatch(manifest(), /POST_NOTIFICATIONS/)
    const main = source('packaging/mr-code/client/MainActivity.java')
    assert.doesNotMatch(main, /WebChromeClient|NotificationManager|Notification\.Builder/)
})
