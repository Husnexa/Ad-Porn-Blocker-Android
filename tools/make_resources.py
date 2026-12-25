"""Writes strings.xml for each language and the whole AndroidManifest.xml, with its <queries> list from Catalog.kt."""
import re
from pathlib import Path
from xml.sax.saxutils import escape
MAIN = Path(__file__).resolve().parent.parent / "app/src/main"
KEYS = ["scope","android_version","none_found","read_only","limits","share","needed","already_off","why_ad_service","why_lock_screen","why_installer","why_store","why_browser","why_side_screen","why_app_with_ads","why_tracking","why_home_screen"]
T = {
"values": (["Finds the ads your phone itself shows: lock screen, home screen, the maker's apps and promo notifications. Not ads in YouTube or games.",
 "Android %1$s","No known ad apps found","Nothing changes on your phone until you press a button.",
 "Checked against %1$d known apps. An app that is not on this list is not shown here, so your phone may have others.",
 "Share this report","Your phone needs this app. Do not remove it.","Already switched off",
 "Sends ads to the phone maker's own apps.","Can show ads and promoted stories on your lock screen.","Can install or suggest promoted apps.",
 "App store that can send promo notifications.","Browser that can show ads and send promo notifications.","Page beside your home screen that can show ads and promoted news.",
 "This app can show ads inside it.","Collects data about how you use the phone. It can be used to choose ads for you.","Your home screen app. It can show ads and suggested apps."],
 "%d possible ad source found","%d possible ad sources found"),
"values-ur": (["یہ ایپ وہ اشتہار ڈھونڈتی ہے جو آپ کا فون خود دکھاتا ہے: لاک اسکرین، ہوم اسکرین، کمپنی کی ایپس اور تشہیری نوٹیفکیشن۔ یوٹیوب یا گیمز کے اشتہار اس میں شامل نہیں۔",
 "اینڈرائیڈ %1$s","اشتہار والی کوئی معلوم ایپ نہیں ملی","جب تک آپ بٹن نہ دبائیں، فون میں کچھ تبدیل نہیں ہوتا۔",
 "%1$d معلوم ایپس کی فہرست سے جانچا گیا۔ جو ایپ اس فہرست میں نہیں وہ یہاں نظر نہیں آئے گی، اس لیے فون میں اور بھی ہو سکتی ہیں۔",
 "یہ رپورٹ بھیجیں","فون کو اس ایپ کی ضرورت ہے۔ اسے نہ ہٹائیں۔","پہلے سے بند ہے",
 "کمپنی کی اپنی ایپس میں اشتہار بھیجتی ہے۔","لاک اسکرین پر اشتہار اور تشہیری خبریں دکھا سکتی ہے۔","تشہیری ایپس انسٹال یا تجویز کر سکتی ہے۔",
 "ایپ اسٹور جو تشہیری نوٹیفکیشن بھیج سکتا ہے۔","براؤزر جو اشتہار دکھا سکتا ہے اور تشہیری نوٹیفکیشن بھیج سکتا ہے۔","ہوم اسکرین کے ساتھ والا صفحہ جو اشتہار اور تشہیری خبریں دکھا سکتا ہے۔",
 "اس ایپ کے اندر اشتہار آ سکتے ہیں۔","فون کے استعمال کی معلومات جمع کرتی ہے، جن سے آپ کے لیے اشتہار چنے جا سکتے ہیں۔","آپ کی ہوم اسکرین کی ایپ۔ یہ اشتہار اور تجویز کردہ ایپس دکھا سکتی ہے۔"],
 "اشتہار کا %d ممکنہ ذریعہ ملا","اشتہار کے %d ممکنہ ذرائع ملے"),
"values-hi": (["यह ऐप वे विज्ञापन ढूँढता है जो आपका फ़ोन खुद दिखाता है: लॉक स्क्रीन, होम स्क्रीन, कंपनी के ऐप और प्रचार वाले नोटिफ़िकेशन। YouTube या गेम के विज्ञापन इसमें शामिल नहीं हैं।",
 "Android %1$s","विज्ञापन वाला कोई ज्ञात ऐप नहीं मिला","जब तक आप बटन न दबाएँ, फ़ोन में कुछ नहीं बदलता।",
 "%1$d ज्ञात ऐप की सूची से जाँचा गया। जो ऐप इस सूची में नहीं है वह यहाँ नहीं दिखेगा, इसलिए फ़ोन में और भी हो सकते हैं।",
 "यह रिपोर्ट भेजें","फ़ोन को इस ऐप की ज़रूरत है। इसे न हटाएँ।","पहले से बंद है",
 "कंपनी के अपने ऐप में विज्ञापन भेजता है।","लॉक स्क्रीन पर विज्ञापन और प्रचार वाली ख़बरें दिखा सकता है।","प्रचार वाले ऐप इंस्टॉल कर सकता है या सुझा सकता है।",
 "ऐप स्टोर जो प्रचार वाले नोटिफ़िकेशन भेज सकता है।","ब्राउज़र जो विज्ञापन दिखा सकता है और प्रचार वाले नोटिफ़िकेशन भेज सकता है।","होम स्क्रीन के बगल का पेज जो विज्ञापन और प्रचार वाली ख़बरें दिखा सकता है।",
 "इस ऐप के अंदर विज्ञापन आ सकते हैं।","फ़ोन के इस्तेमाल की जानकारी जमा करता है, जिससे आपके लिए विज्ञापन चुने जा सकते हैं।","आपकी होम स्क्रीन का ऐप। यह विज्ञापन और सुझाए गए ऐप दिखा सकता है।"],
 "विज्ञापन का %d संभावित स्रोत मिला","विज्ञापन के %d संभावित स्रोत मिले"),
}
# Places people see ads, and the steps for each phone family. '|' separates steps.
MORE = {'values': {'back': 'Back', 'version': 'Version %1$s', 'update_check': 'Check for updates', 'update_checking': 'Checking…', 'update_none': 'You have the newest version', 'update_failed': 'Could not check. Try again in a while.', 'update_new': 'New version %1$s is ready', 'update_get': 'Press Update, then say yes when the phone asks. The first time, the phone also wants you to allow installs from this app.', 'update_loading': 'Downloading… %1$d%%', 'update_bad': 'The download did not work. Check the internet and press Update again.', 'update_do': 'Update', 'update_tap': 'Tap to update', 'update_channel': 'New versions', 'ask': 'Where do you see ads?',
            'apps_here': 'Found on your phone',
            'none_here': 'No known app found for this place. The steps above can still help.',
            'steps': 'How to switch it off',
            'steps_note': 'Menu names can differ a little on your phone.',
            'lock': 'Lock screen',
            'lock_s': 'Pictures, news or ads before you unlock',
            'home': 'Home screen',
            'home_s': 'Hot Apps folders, suggested apps, news page',
            'notifications': 'Notifications',
            'notifications_s': 'Offers and app promotions',
            'own_apps': "Phone's own apps",
            'own_apps_s': 'Security, Music, Browser, Themes, File Manager',
            'popup': 'Pop-ups over everything',
            'popup_s': 'Full-screen ads when no app is open',
            'install': 'Apps that install themselves',
            'install_s': 'New apps or games you did not choose',
            'st_lock_any': 'Open Settings.|Open the lock screen or wallpaper page.|Switch off Glance, Wallpaper Carousel or Magazine, whichever is there.',
            'st_lock_oppo': 'Open Settings.|Open "Home screen & Lock screen".|Open "Glance" and switch it off.',
            'st_lock_vivo': 'Open Settings.|Open "System management".|Switch off "Lock screen posters".',
            'st_lock_samsung': 'Open Settings.|Open "Wallpaper and style".|Open "Wallpaper services" and choose "None".',
            'st_home_any': 'Press and hold an empty spot on the home screen.|Open the home screen settings.|Switch off app suggestions and the news page.',
            'st_home_xiaomi': 'Swipe to the page beside your home screen (App Vault).|Open its menu, then "Manage services".|Switch off "App suggestions" and "Ads".',
            'st_home_oppo': 'Open the App Market.|Open its Settings.|Switch off "Hot Apps" and "Hot Games".',
            'st_home_vivo': 'Open the V-Appstore.|Open its Settings.|Switch off Hot Apps and Hot Games on the home screen.',
            'st_home_transsion': 'Press and hold an empty spot on the home screen.|Open "Desktop settings", then "Other settings".|Switch off "Application recommendation" and "Hot searches".|Switch off "Zero Screen" to '
                                 'remove the news page.',
            'st_notifications_any': "When an ad notification comes, press and hold it.|The phone shows which app sent it.|Switch off that app's notifications. This also stops its useful ones.",
            'st_own_apps_any': 'Open the app that shows ads.|Open its Settings.|Switch off "Show ads" and "Recommendations", if they are there.',
            'st_own_apps_xiaomi': 'Open Settings, then "Fingerprints, face data, and screen lock". On older phones: "Passwords & Security".|Open "Authorization & revocation".|Switch off "msa" and press "Revoke".|Then '
                                  'open Security, Themes, Downloads and Music one by one. In each one\'s Settings switch off "Show ads" or "Recommendations".|In Mi Video: open your profile, then Settings, and switch off "Personalized recommendations". It can come back on after 90 days.',
            'st_own_apps_samsung': 'Open Settings, then "Privacy".|Open "Customization Service".|Switch off customised ads.',
            'st_popup_any': 'Open Settings, then Apps.|Open "Special access", then "Display over other apps". On Samsung: "Appear on top".|Switch it off for any app you do not know.|If the ads stay, switch it off for the apps you installed just before they began.',
            'st_install_any': 'Open Settings, then Apps.|Open an app from the list below.|Open "Notifications" and switch them off.|If there is "Install unknown apps", switch it off too.'},
 'values-ur': {'back': 'واپس', 'version': 'ورژن %1$s', 'update_check': 'نیا ورژن دیکھیں', 'update_checking': 'دیکھ رہے ہیں…', 'update_none': 'آپ کے پاس سب سے نیا ورژن ہے', 'update_failed': 'معلوم نہیں ہو سکا۔ تھوڑی دیر بعد دوبارہ دیکھیں۔', 'update_new': 'نیا ورژن %1$s آ گیا ہے', 'update_get': 'نیچے والا بٹن دبائیں، پھر فون پوچھے تو اجازت دے دیں۔ پہلی بار فون اس ایپ سے انسٹال کرنے کی اجازت بھی مانگتا ہے۔', 'update_loading': 'ڈاؤن لوڈ ہو رہا ہے… %1$d%%', 'update_bad': 'ڈاؤن لوڈ نہیں ہو سکا۔ انٹرنیٹ دیکھیں اور دوبارہ دبائیں۔', 'update_do': 'اپ ڈیٹ کریں', 'update_tap': 'اپ ڈیٹ کرنے کے لیے دبائیں', 'update_channel': 'نئے ورژن', 'ask': 'اشتہار کہاں نظر آتے ہیں؟',
               'apps_here': 'آپ کے فون میں ملیں',
               'none_here': 'اس جگہ کی کوئی معلوم ایپ نہیں ملی۔ اوپر کے طریقے سے پھر بھی مدد مل سکتی ہے۔',
               'steps': 'بند کرنے کا طریقہ',
               'steps_note': 'آپ کے فون میں مینیو کے نام تھوڑے مختلف ہو سکتے ہیں۔',
               'lock': 'لاک اسکرین',
               'lock_s': 'فون کھولنے سے پہلے تصویریں، خبریں یا اشتہار',
               'home': 'ہوم اسکرین',
               'home_s': 'Hot Apps فولڈر، تجویز کردہ ایپس، خبروں کا صفحہ',
               'notifications': 'نوٹیفکیشن',
               'notifications_s': 'آفرز اور ایپس کی تشہیر',
               'own_apps': 'فون کی اپنی ایپس',
               'own_apps_s': 'سیکیورٹی، میوزک، براؤزر، تھیمز، فائل مینیجر',
               'popup': 'ہر چیز کے اوپر آنے والے اشتہار',
               'popup_s': 'پوری اسکرین کا اشتہار جب کوئی ایپ نہ کھلی ہو',
               'install': 'خود انسٹال ہونے والی ایپس',
               'install_s': 'نئی ایپس یا گیمز جو آپ نے نہیں چنیں',
               'st_lock_any': 'سیٹنگز کھولیں۔|لاک اسکرین یا وال پیپر کا صفحہ کھولیں۔|Glance، Wallpaper Carousel یا Magazine میں سے جو ہو اسے بند کریں۔',
               'st_lock_oppo': 'سیٹنگز کھولیں۔|"Home screen & Lock screen" کھولیں۔|"Glance" کھول کر بند کریں۔',
               'st_lock_vivo': 'سیٹنگز کھولیں۔|"System management" کھولیں۔|"Lock screen posters" بند کریں۔',
               'st_lock_samsung': 'سیٹنگز کھولیں۔|"Wallpaper and style" کھولیں۔|"Wallpaper services" میں "None" چنیں۔',
               'st_home_any': 'ہوم اسکرین کی خالی جگہ دبا کر رکھیں۔|ہوم اسکرین کی سیٹنگز کھولیں۔|ایپس کی تجاویز اور خبروں کا صفحہ بند کریں۔',
               'st_home_xiaomi': 'ہوم اسکرین کے ساتھ والے صفحے (App Vault) پر جائیں۔|اس کے مینیو میں "Manage services" کھولیں۔|"App suggestions" اور "Ads" بند کریں۔',
               'st_home_oppo': 'App Market کھولیں۔|اس کی سیٹنگز کھولیں۔|"Hot Apps" اور "Hot Games" بند کریں۔',
               'st_home_vivo': 'V-Appstore کھولیں۔|اس کی سیٹنگز کھولیں۔|ہوم اسکرین کے Hot Apps اور Hot Games بند کریں۔',
               'st_home_transsion': 'ہوم اسکرین کی خالی جگہ دبا کر رکھیں۔|"Desktop settings" اور پھر "Other settings" کھولیں۔|"Application recommendation" اور "Hot searches" بند کریں۔|خبروں کا صفحہ ہٹانے کے لیے "Zero '
                                    'Screen" بند کریں۔',
               'st_notifications_any': 'اشتہار والا نوٹیفکیشن آئے تو اسے دبا کر رکھیں۔|فون بتائے گا کہ یہ کس ایپ نے بھیجا۔|اس ایپ کے نوٹیفکیشن بند کریں۔ اس سے اس کے کام والے نوٹیفکیشن بھی بند ہو جائیں گے۔',
               'st_own_apps_any': 'جس ایپ میں اشتہار آتے ہیں اسے کھولیں۔|اس کی سیٹنگز کھولیں۔|"Show ads" اور "Recommendations" موجود ہوں تو بند کریں۔',
               'st_own_apps_xiaomi': 'سیٹنگز میں "Fingerprints, face data, and screen lock" کھولیں۔ پرانے فون میں "Passwords & Security"۔|"Authorization & revocation" کھولیں۔|"msa" بند کریں اور "Revoke" دبائیں۔|پھر '
                                     'سیکیورٹی، تھیمز، ڈاؤن لوڈز اور میوزک باری باری کھولیں۔ ہر ایک کی سیٹنگز میں "Show ads" یا "Recommendations" بند کریں۔|Mi Video میں اپنی پروفائل اور پھر سیٹنگز کھولیں، اور "Personalized recommendations" بند کریں۔ یہ 90 دن بعد دوبارہ چالو ہو سکتا ہے۔',
            'st_own_apps_samsung': 'سیٹنگز میں "Privacy" کھولیں۔|"Customization Service" کھولیں۔|اپنی پسند کے اشتہار (customised ads) بند کریں۔',
               'st_popup_any': 'سیٹنگز میں ایپس کھولیں۔|"Special access" اور پھر "Display over other apps" کھولیں۔ سام سنگ میں "Appear on top"۔|جس ایپ کو آپ نہیں جانتے اس کے لیے بند کریں۔|اشتہار پھر بھی آئیں تو ان ایپس کے لیے بھی بند کریں جو اشتہار شروع ہونے سے ذرا پہلے انسٹال کی تھیں۔',
               'st_install_any': 'سیٹنگز میں ایپس کھولیں۔|نیچے کی فہرست میں سے ایپ کھولیں۔|"Notifications" کھول کر بند کریں۔|"Install unknown apps" نظر آئے تو اسے بھی بند کریں۔'},
 'values-hi': {'back': 'वापस', 'version': 'वर्शन %1$s', 'update_check': 'नया वर्शन देखें', 'update_checking': 'देख रहे हैं…', 'update_none': 'आपके पास सबसे नया वर्शन है', 'update_failed': 'पता नहीं चल सका। थोड़ी देर बाद फिर देखें।', 'update_new': 'नया वर्शन %1$s आ गया है', 'update_get': 'नीचे वाला बटन दबाएँ, फिर फ़ोन पूछे तो अनुमति दें। पहली बार फ़ोन इस ऐप से इंस्टॉल करने की अनुमति भी माँगता है।', 'update_loading': 'डाउनलोड हो रहा है… %1$d%%', 'update_bad': 'डाउनलोड नहीं हो सका। इंटरनेट देखें और फिर से दबाएँ।', 'update_do': 'अपडेट करें', 'update_tap': 'अपडेट करने के लिए दबाएँ', 'update_channel': 'नए वर्शन', 'ask': 'विज्ञापन कहाँ दिखते हैं?',
               'apps_here': 'आपके फ़ोन में मिले',
               'none_here': 'इस जगह का कोई ज्ञात ऐप नहीं मिला। ऊपर के तरीके से फिर भी मदद मिल सकती है।',
               'steps': 'बंद करने का तरीका',
               'steps_note': 'आपके फ़ोन में मेन्यू के नाम थोड़े अलग हो सकते हैं।',
               'lock': 'लॉक स्क्रीन',
               'lock_s': 'फ़ोन खोलने से पहले तस्वीरें, ख़बरें या विज्ञापन',
               'home': 'होम स्क्रीन',
               'home_s': 'Hot Apps फ़ोल्डर, सुझाए गए ऐप, ख़बरों का पेज',
               'notifications': 'नोटिफ़िकेशन',
               'notifications_s': 'ऑफ़र और ऐप का प्रचार',
               'own_apps': 'फ़ोन के अपने ऐप',
               'own_apps_s': 'सिक्योरिटी, म्यूज़िक, ब्राउज़र, थीम, फ़ाइल मैनेजर',
               'popup': 'हर चीज़ के ऊपर आने वाले विज्ञापन',
               'popup_s': 'पूरी स्क्रीन का विज्ञापन जब कोई ऐप न खुला हो',
               'install': 'खुद इंस्टॉल होने वाले ऐप',
               'install_s': 'नए ऐप या गेम जो आपने नहीं चुने',
               'st_lock_any': 'सेटिंग्स खोलें।|लॉक स्क्रीन या वॉलपेपर का पेज खोलें।|Glance, Wallpaper Carousel या Magazine में से जो हो उसे बंद करें।',
               'st_lock_oppo': 'सेटिंग्स खोलें।|"Home screen & Lock screen" खोलें।|"Glance" खोलकर बंद करें।',
               'st_lock_vivo': 'सेटिंग्स खोलें।|"System management" खोलें।|"Lock screen posters" बंद करें।',
               'st_lock_samsung': 'सेटिंग्स खोलें।|"Wallpaper and style" खोलें।|"Wallpaper services" में "None" चुनें।',
               'st_home_any': 'होम स्क्रीन की खाली जगह दबाकर रखें।|होम स्क्रीन की सेटिंग्स खोलें।|ऐप के सुझाव और ख़बरों का पेज बंद करें।',
               'st_home_xiaomi': 'होम स्क्रीन के बगल वाले पेज (App Vault) पर जाएँ।|उसके मेन्यू में "Manage services" खोलें।|"App suggestions" और "Ads" बंद करें।',
               'st_home_oppo': 'App Market खोलें।|उसकी सेटिंग्स खोलें।|"Hot Apps" और "Hot Games" बंद करें।',
               'st_home_vivo': 'V-Appstore खोलें।|उसकी सेटिंग्स खोलें।|होम स्क्रीन के Hot Apps और Hot Games बंद करें।',
               'st_home_transsion': 'होम स्क्रीन की खाली जगह दबाकर रखें।|"Desktop settings" और फिर "Other settings" खोलें।|"Application recommendation" और "Hot searches" बंद करें।|ख़बरों का पेज हटाने के लिए "Zero '
                                    'Screen" बंद करें।',
               'st_notifications_any': 'विज्ञापन वाला नोटिफ़िकेशन आए तो उसे दबाकर रखें।|फ़ोन बताएगा कि यह किस ऐप ने भेजा।|उस ऐप के नोटिफ़िकेशन बंद करें। इससे उसके काम के नोटिफ़िकेशन भी बंद हो जाएँगे।',
               'st_own_apps_any': 'जिस ऐप में विज्ञापन आते हैं उसे खोलें।|उसकी सेटिंग्स खोलें।|"Show ads" और "Recommendations" हों तो बंद करें।',
               'st_own_apps_xiaomi': 'सेटिंग्स में "Fingerprints, face data, and screen lock" खोलें। पुराने फ़ोन में "Passwords & Security"।|"Authorization & revocation" खोलें।|"msa" बंद करें और "Revoke" दबाएँ।|फिर '
                                     'सिक्योरिटी, थीम, डाउनलोड और म्यूज़िक एक-एक करके खोलें। हर एक की सेटिंग्स में "Show ads" या "Recommendations" बंद करें।|Mi Video में अपनी प्रोफ़ाइल और फिर सेटिंग्स खोलें, और "Personalized recommendations" बंद करें। यह 90 दिन बाद फिर चालू हो सकता है।',
            'st_own_apps_samsung': 'सेटिंग्स में "Privacy" खोलें।|"Customization Service" खोलें।|अपनी पसंद के विज्ञापन (customised ads) बंद करें।',
               'st_popup_any': 'सेटिंग्स में ऐप खोलें।|"Special access" और फिर "Display over other apps" खोलें। Samsung में "Appear on top"।|जिस ऐप को आप नहीं जानते उसके लिए बंद करें।|विज्ञापन फिर भी आएँ तो उन ऐप के लिए भी बंद करें जो विज्ञापन शुरू होने से ठीक पहले इंस्टॉल किए थे।',
               'st_install_any': 'सेटिंग्स में ऐप खोलें।|नीचे की सूची में से ऐप खोलें।|"Notifications" खोलकर बंद करें।|"Install unknown apps" दिखे तो उसे भी बंद करें।'}}
assert len({frozenset(v) for v in MORE.values()}) == 1
import json
for folder, more in json.loads((Path(__file__).parent / "strings_filter.json").read_text(encoding="utf-8")).items(): MORE[folder].update(more)
assert len({frozenset(v) for v in MORE.values()}) == 1
esc = lambda s: escape(s).replace("'", "\\'").replace('"', '\\"')
for folder, (texts, one, other) in T.items():
    assert len(texts) == len(KEYS), folder
    out = ["<resources>"]
    if folder == "values": out.append('    <string name="app_name" translatable="false">Ad &amp; Porn Blocker</string>')
    if folder == "values": out.append('    <string name="made_by" translatable="false">Developed by M. Husnan</string>')
    out += [f'    <string name="{k}">{esc(t)}</string>' for k, t in zip(KEYS, texts) if k not in ("read_only", "scope", "android_version")]
    out += [f'    <string name="{k}">{esc(t)}</string>' for k, t in MORE[folder].items() if k != "_b"]
    b1, b2 = MORE[folder]["_b"]
    out += ['    <plurals name="blocked">', f'        <item quantity="one">{esc(b1)}</item>', f'        <item quantity="other">{esc(b2)}</item>', "    </plurals>"]
    out += ['    <plurals name="found">', f'        <item quantity="one">{esc(one)}</item>', f'        <item quantity="other">{esc(other)}</item>', "    </plurals>", "</resources>", ""]
    (MAIN / f"res/{folder}/strings.xml").write_text("\n".join(out), encoding="utf-8", newline="\n")
src = (MAIN / "java/pk/husnexa/removephoneads/Catalog.kt").read_text(encoding="utf-8")
pkgs = sorted(set(re.findall(r'"(com\.[\w.]+)"', src)))
q = "\n".join(f'        <package android:name="{p}" />' for p in pkgs)
(MAIN / "AndroidManifest.xml").write_text(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <!-- Written by tools/make_resources.py. The app can only see the apps named here. -->
    <!-- To ask GitHub whether a newer version is out, and to pass name lookups on to the network's own DNS server. -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <!-- Android 11 and lower: needed to be told which real network is in use. Changes no setting. -->
    <uses-permission
        android:name="android.permission.CHANGE_NETWORK_STATE"
        android:maxSdkVersion="30" />
    <!-- Keeps the filter running, shows that it is on, and starts it again after a restart. -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <!-- Only for the page that says who blocked an adult site. The user allows it in Settings or leaves it. -->
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <!-- Only for updates of this app. Android asks the user every time. -->
    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />

    <queries>
        <!-- Apps with an icon, for the "An app is not working?" list. -->
        <intent>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent>
{q}
    </queries>

    <application
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_rules"
        android:icon="@mipmap/icon"
        android:label="@string/app_name"
        android:networkSecurityConfig="@xml/network"
        android:supportsRtl="true"
        android:theme="@style/App">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity
            android:name=".PlaceActivity"
            android:exported="false" />
        <activity
            android:name=".AppsActivity"
            android:exported="false" />
        <activity
            android:name=".ServersActivity"
            android:exported="false" />
        <activity
            android:name=".SitesActivity"
            android:exported="false" />
        <activity
            android:name=".KeepActivity"
            android:exported="false" />
        <provider
            android:name=".UpdateFile"
            android:authorities="${{applicationId}}.update"
            android:exported="false"
            android:grantUriPermissions="true" />
        <!-- Android allows systemExempted for the active VPN app; lint only knows the alarm permissions. -->
        <service
            android:name=".FilterService"
            android:exported="false"
            android:foregroundServiceType="systemExempted"
            android:permission="android.permission.BIND_VPN_SERVICE"
            tools:ignore="ForegroundServicePermission">
            <intent-filter>
                <action android:name="android.net.VpnService" />
            </intent-filter>
        </service>
        <service
            android:name=".FilterTile"
            android:exported="true"
            android:icon="@drawable/ic_shield"
            android:label="@string/app_name"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
        </service>
        <service
            android:name=".CheckJob"
            android:exported="false"
            android:permission="android.permission.BIND_JOB_SERVICE" />
        <receiver
            android:name=".BootReceiver"
            android:exported="false">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
            </intent-filter>
        </receiver>
    </application>
</manifest>
''', encoding="utf-8", newline="\n")
print(len(pkgs), "packages")
