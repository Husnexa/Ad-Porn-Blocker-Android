# Ad & Porn Blocker for Android

A free app that blocks ads inside many Android apps and games, and known adult (18+) sites. Your apps keep working. No root needed.

**[Download for Android 7 and newer](https://github.com/Husnexa/Ad-Porn-Blocker-Android/releases/latest)**

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/screens-dark.png">
  <img src="docs/images/screens-light.png" alt="Three phones: the home screen with 46 ad and tracking requests stopped, the page Blocked by Ad &amp; Porn Blocker over a browser, and the home screen in Urdu" width="860">
</picture>

*The numbers and the site name in these pictures are examples.*

## Before and after

![A made-up game on two phones: without the app a full-screen advert covers it after level 1, with the app level 2 starts at once](docs/images/before-after.gif)

A drawing with a made-up game and advert, to show the idea.

## What it does

- **Blocks about 90,000 ad and tracking servers** for all apps on the phone, not only the browser.
- **Blocks about 965,000 adult sites** from the start. One switch turns this off. Google, Bing and DuckDuckGo hide such results too.
- **Says who blocked a site**: instead of only the browser's error, you see a page with the reason and what to do if it is a mistake.
- **Leaves your apps alone**: it never removes or disables an app. If one does not work without its ads, switch the filter off for that app only.
- **Shows where other ads come from**: lock screen, notifications, pop-ups or the phone maker's own apps, and which setting turns them off.
- **Tells you about a new version** at the top of the main screen, with an **Update** button.
- **Speaks English, Urdu and Hindi**, in a light or dark theme.

<img src="docs/images/tour.gif" alt="A look around: the home screen before and after pressing Stop ads, then the pages for blocked sites, for apps that do not work, for keeping the filter running, the theme, and the card about a new version" width="320">

## Install

1. On your phone, download `AdPornBlocker-0.9.18.apk` from the [releases page](https://github.com/Husnexa/Ad-Porn-Blocker-Android/releases/latest).
2. Open it. Android asks to allow installing from your browser or file manager, because the app does not come from the Play Store. Allow it and press **Install**.
3. Open the app, press **Stop ads**, and press **OK** when Android asks about a VPN connection.
4. The phone's page **Display over other apps** opens by itself. Switch on Ad & Porn Blocker there, once. It is only used for the page that says who blocked a site; without it you get a short message instead.

If that switch is grey, open **App info** of Ad & Porn Blocker in the phone's settings, press the three dots at the top, and choose **Allow restricted settings**.

Phones by Xiaomi, Oppo, Vivo and others may stop the app in the background. The page **Keep ads stopped** shows the settings that prevent it.

**Updates:** press **Update** on the card in the app. The app downloads the new version itself, then the phone asks you to confirm. The first time, the phone also wants you to allow installs from this app. You get one notification for each new version. In version 0.9.17 and older, the update opens in the browser.

## What it cannot do

- **Ads in YouTube, Facebook, Instagram and TikTok usually stay.** They come from the same servers as the videos and posts.
- **Only one VPN can run at a time** on Android, so it does not work together with another VPN app.
- A browser with **its own VPN or secure DNS** goes around it.
- New adult sites that are on no list yet still open, and pictures inside other apps and sites still show.
- Anyone who uses the phone can switch it off. **It is not a lock for children.**
- Some bank and video apps refuse to work while any VPN runs. Switch the filter off for them under **An app is not working?**

The page about blocked sites can also appear when an ordinary site contains a piece of an adult site. Press **Close** to go on.

This version was tested on emulators with Android 7, 11 and 15, earlier ones also with Android 9 and 13, and an earlier version was used on one real Xiaomi phone. If something does not work on your phone, please [open an issue](https://github.com/Husnexa/Ad-Porn-Blocker-Android/issues) with the phone model and Android version.

## How it works, and your privacy

- Apps ask a DNS server where to find an ad server. The app uses Android's VPN function to answer these questions **on your phone**: names on the block lists do not open, all others go to your network's own DNS server.
- Your pages, messages and passwords do not pass through the app, only the names of the servers.
- No account, no ads, no statistics. The app only asks GitHub if there is a new version: when you open it, and twice a day while the filter runs.

## Build it yourself

With JDK 17 and the Android SDK (platform 36):

```
./gradlew testReleaseUnitTest assembleRelease
```

Without the release key the file is signed with a test key and cannot update an installed release.

## On your PC

[Ad Blocker & Porn Blocker](https://github.com/Husnexa/Ad-Blocker-Porn-Blocker) does the same for Windows.

## Support

Questions, problems or ideas: email **[support@husnexa.pk](mailto:support@husnexa.pk)** or [open an issue](https://github.com/Husnexa/Ad-Porn-Blocker-Android/issues).

Website: **[husnexa.pk/apps/ad-porn-blocker-android](https://husnexa.pk/apps/ad-porn-blocker-android/)**

## Licence

[MIT](LICENSE). The block lists come from other projects, see [THIRD-PARTY.md](THIRD-PARTY.md).

Developed by **M. Husnan**
