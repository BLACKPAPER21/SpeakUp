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
cat >> index.html <<'EOF'
<script type="module">
const wait = ms => new Promise(resolve => setTimeout(resolve,ms));
async function until(test) {
  for(let i=0;i<80;i++) {
    if(test()) return;
    await wait(50);
  }
  throw Error(String(test));
}
try {
  await until(()=>document.querySelector(".lang-switch"));
  const home = document.querySelector(".bar-btn");
  if (document.documentElement.scrollWidth>innerWidth) throw Error("Horizontal overflow");
  if (!getComputedStyle(document.querySelector(".hero")).backgroundImage.includes("market.png")) throw Error("Artwork missing");
  for (const b of [...document.querySelectorAll(".bar-btn")].slice(1)) {
    b.click();
    await until(()=>b.getAttribute("aria-current")==="page");
    await wait(250);
    if (!document.querySelector("main")?.innerText.trim()) throw Error(b.innerText);
  }
  home.click();
  await until(()=>document.querySelector(".lang-switch"));
  document.querySelector(".btn.primary.xl").click();
  await until(()=>document.querySelector("#notes"));
  document.body.dataset.smoke="ok";
} catch (error) {document.body.dataset.failure=error.message;}
</script>
EOF
python3 -m http.server 8900 --bind 127.0.0.1 &
server=$!
trap 'kill "$server"' EXIT
sleep 1
google-chrome --headless --disable-gpu --window-size=390,844 --virtual-time-budget=12000 --dump-dom http://127.0.0.1:8900/ > "$work/page"
grep -o '<body[^>]*>' "$work/page"
grep -q 'data-smoke="ok"' "$work/page"
