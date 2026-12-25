"""Turns StevenBlack/hosts (MIT licence) into app/src/main/assets/adservers.txt.
Usage: python tools/make_blocklist.py <hosts file> <its licence file>
Lines starting with '*.' cover every name below them; the rest match exactly."""
import re, sys
from pathlib import Path
# Companies and hosts that only serve ads, so every name below them can go. Each one was found in a second published
# list as well (2026-12-24), except the first group, which was checked by hand.
WHOLE = """doubleclick.net googlesyndication.com googleadservices.com admob.com adservice.google.com inmobi.com an.facebook.com
ad.xiaomi.com ad.intl.xiaomi.com samsungads.com ads.heytapmobi.com ads.heytapmobile.com ads.oppomobile.com
applovin.com applvn.com unityads.unity3d.com iads.unity3d.com mediation.unity3d.com mz.unity3d.com unityads.unitychina.cn
vungle.com liftoff.io mopub.com ironsrc.com ironsrc.mobi supersonicads.com chartboost.com adcolony.com startapp.com
startappservice.com pangle.io pangleglobal.com pangolin-sdk-toutiao.com pangolin-sdk-toutiao1.com mintegral.com mintegral.net
mtgglobals.com rayjump.com anythinktech.com toponad.com toponadss.com tradplusad.com yandexadexchange.net yango-ads.com
ad.mail.ru target.my.com fyber.com inner-active.mobi inmobicdn.net smaato.com smaato.net moloco.com bidmachine.io
tapjoy.com tapjoyads.com kidoz.net superawesome.tv ogury.com presage.io hyprmx.com pubnative.net loopme.me appodeal.com
mobfox.com maticooads.com bidease.com flat-ads.com zucks.net adivery.com pubscale.com appnext.com mobilefuse.com appier.net
propellerads.com propeller-tracking.com adsterra.com popads.net clickadu.com exoclick.com rtbhouse.com
adnxs.com criteo.com criteo.net pubmatic.com openx.net casalemedia.com moatads.com taboola.com outbrain.com smartadserver.com
3lift.com teads.tv sharethrough.com adform.net indexww.com media.net
ad.india.xiaomi.com sdkconfig.india.xiaomi.com sdkconfig.xiaomi.com sdkconfig.intl.xiaomi.com sdkconfig.eu.xiaomi.com
sdkconfig.rus.xiaomi.com hisavana.com eagllwin.com""".split()
# In the list, but links, cookie questions or the phone's own settings and security app need them.
KEEP = """api.branch.io api2.branch.io branch.io cdn.branch.io vulcan.branch.io jhqvy.app.link cdn.cookielaw.org geolocation.onetrust.com vendorlist.consensu.org
click.discord.com s.click.aliexpress.com api.sec.intl.miui.com authbe.sec.intl.miui.com flash.sec.intl.miui.com api.setting.intl.miui.com""".split()
ok = re.compile(r"[a-z0-9_-]+(\.[a-z0-9_-]+)+")
names = {l.split()[1].lower() for l in Path(sys.argv[1]).read_text(encoding="utf-8").splitlines() if l.startswith("0.0.0.0 ")}
names = {n for n in names if ok.fullmatch(n) and re.search("[a-z]", n.rsplit(".", 1)[1])}
names = {n for n in names if not any(n == w or n.endswith("." + w) for w in WHOLE)}
names -= set(KEEP)
assets = Path(__file__).resolve().parent.parent / "app/src/main/assets"
assets.mkdir(exist_ok=True)
(assets / "adservers.txt").write_text("\n".join(["*." + w for w in sorted(WHOLE)] + sorted(names)) + "\n", encoding="ascii", newline="\n")
(assets / "adservers-licence.txt").write_text("adservers.txt comes from https://github.com/StevenBlack/hosts\n\n" + Path(sys.argv[2]).read_text(encoding="utf-8"), encoding="utf-8", newline="\n")
print(len(WHOLE), "whole,", len(names), "exact")
