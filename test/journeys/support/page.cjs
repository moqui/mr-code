// The entry page of the client (packaging/mr-code/client/index.html and connect.js) in a Node vm with a small DOM.
// - The page sees a fixed clock: Date is 2026-12-15 12:00 in America/Denver, Intl defaults to en-US, and there are no
//   timers. connect.js reads no time; the fixed clock makes sure no journey can read the real one through the page.
// - localStorage is the app's WebView storage: give the same storage to a new page to open the app again.
// - location is file:///android_asset/index.html on Android (MainActivity) or a file URL on Linux (main.cjs).
'use strict'
const vm = require('node:vm')
const {source} = require('./journey.cjs')

const START = Date.UTC(2026, 11, 15, 19, 0, 0)
const TIME_ZONE = 'America/Denver'
if (new Intl.DateTimeFormat().resolvedOptions().timeZone !== TIME_ZONE) throw new Error('The journeys need TZ=' + TIME_ZONE + ': run test/run-journeys.sh')

function fixedDate() {
    const Real = Date
    class JourneyDate extends Real {
        constructor(...a) { if (a.length) super(...a); else super(START) }
        static now() { return START }
    }
    JourneyDate.parse = Real.parse
    JourneyDate.UTC = Real.UTC
    return JourneyDate
}

class Storage {
    constructor() { this.m = new Map() }
    getItem(k) { return this.m.has(k) ? this.m.get(k) : null }
    setItem(k, v) { this.m.set(k, String(v)) }
}

function text(html) {
    return html.replace(/<style[\s\S]*?<\/style>/g, '').replace(/<script[\s\S]*?<\/script>/g, '').replace(/<[^>]+>/g, ' ')
        .replace(/&rsquo;|’/g, '’').replace(/\s+/g, ' ').trim()
}

/** Opens the entry page. o.android: the Android WebView; o.storage: the WebView storage of an earlier start. */
function open(o = {}) {
    const html = source('packaging/mr-code/client/index.html')
    const script = source('packaging/mr-code/client/connect.js')
    const main = html.slice(html.indexOf('<main>'), html.indexOf('</main>') + 7)
    const ids = new Set([...html.matchAll(/\bid="([^"]+)"/g)].map(m => m[1]))
    const elements = {}
    const element = (name, extra) => (elements[name] = Object.assign({hidden: false, value: '', textContent: ''}, extra))
    const input = element('input', {id: 'server', placeholder: (html.match(/placeholder="([^"]+)"/) || [])[1]})
    const output = element('output')
    const form = element('form')
    const assigned = []
    const document = {
        getElementById: id => (ids.has(id) ? elements[id] || element(id, {id, hidden: /\bhidden\b/.test((html.match(new RegExp('<[^>]*id="' + id + '"[^>]*>')) || [''])[0])}) : null),
        querySelector: sel => ({input, output, form}[sel] || null),
    }
    const storage = o.storage || new Storage()
    const location = o.android
        ? {protocol: 'file:', pathname: '/android_asset/index.html', assign: u => assigned.push(u)}
        : {protocol: 'file:', pathname: '/opt/MR Code/resources/app/index.html', assign: u => assigned.push(u)}
    const context = vm.createContext({
        document, location, localStorage: storage, URL, Date: fixedDate(),
        Intl: Object.assign(Object.create(Intl), {DateTimeFormat: (l, x) => new Intl.DateTimeFormat(l || 'en-US', Object.assign({timeZone: TIME_ZONE}, x))}),
    })
    vm.runInContext(script, context, {filename: 'connect.js'})
    const page = {
        storage, input, output, assigned, ids, text: text(main), html,
        /** Types an address and records "Continue to sign in" (or "Open older node" with legacy). */
        submit(address, legacy) {
            input.value = address
            output.textContent = ''
            form.onsubmit({preventDefault() {}, submitter: legacy ? {id: 'legacy'} : {id: ''}})
            return assigned[assigned.length - 1]
        },
    }
    return page
}

module.exports = {open, Storage}
