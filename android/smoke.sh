#!/usr/bin/env bash
set -eu
apk=$(realpath "$1")
sdk=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
"$sdk/apksigner" verify "$apk"
work=$(mktemp -d)
cd "$work"
unzip -q "$apk" 'assets/*'
cd assets
test -s market.png
test -s figtree/Figtree.ttf
test -s caprasimo/Caprasimo-Regular.ttf
grep -q 'mobile.css' index.html
! grep -q 'registerSW.js' index.html
python3 -m http.server 8900 --bind 127.0.0.1 &
server=$!
chromedriver --port=9515 &
driver=$!
trap 'kill "$server" "$driver"' EXIT
sleep 1
python3 - <<'PY'
import json, time, urllib.request

def post(path, data):
    req = urllib.request.Request("http://127.0.0.1:9515" + path, json.dumps(data).encode(), {"Content-Type":"application/json"})
    return json.load(urllib.request.urlopen(req, timeout=30))["value"]

opts = {"args":["--headless","--disable-gpu","--use-fake-device-for-media-stream","--use-fake-ui-for-media-stream"],
        "mobileEmulation":{"deviceMetrics":{"width":390,"height":844,"pixelRatio":1}}}
session = post("/session", {"capabilities":{"alwaysMatch":{"browserName":"chrome","goog:chromeOptions":opts}}})
base = "/session/" + session["sessionId"]
post(base + "/url", {"url":"http://127.0.0.1:8900/"})

def js(expr):
    return post(base + "/execute/sync", {"script":"return " + expr, "args":[]})

def wait(expr):
    for i in range(80):
        if js(expr):
            return
        time.sleep(.15)
    raise AssertionError(expr)

try:
    wait('document.querySelector(".lang-switch") !== null')
    assert js("document.documentElement.scrollWidth <= innerWidth")
    assert js('getComputedStyle(document.querySelector(".hero")).backgroundImage.includes("market.png")')
    for i in (1,2,3,0):
        btn = f'document.querySelectorAll(".bar-btn")[{i}]'
        js(btn + '.click()')
        wait(btn + '.getAttribute("aria-current")==="page"')
        time.sleep(.4)
        print(js("document.querySelector('main').innerText.slice(0,70)"))
        assert js("document.querySelector('main').innerText.trim().length > 0")
    wait('!!document.querySelector(".lang-switch")')
    js('document.querySelector(".btn.primary.xl").click()')
    wait('!!document.querySelector("#notes")')
    js('document.querySelector(".immersive .btn.primary").click()')
    wait('!!document.querySelector(".rec-pill")')
    time.sleep(2)
    js('document.querySelector(".immersive .btn.primary").click()')
    wait('!!document.querySelector(".result-cols")')
    print('Navigation, practice and simulated media capture passed')
except Exception:
    print(js("document.body.innerText.slice(0,700)"))
    print(post(base + "/log", {"type":"browser"})[-5:])
    raise
PY
