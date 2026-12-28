# সোনার গ্রাম / Sonar Gram — v1.2.9
অফলাইন গ্রাম সিমুলেশন গেম (Kotlin, কাস্টম Canvas ইঞ্জিন)।
বাংলা/English, প্রধান/বিরতি মেনু, প্রোফাইল, সেটিংস, সেভ স্লট,
টিউটোরিয়াল, দৈনিক পুরস্কার, মানচিত্র, ক্রেডিট — অফলাইনে খেলুন। অনলাইনে খেলার সেটিংস ও প্রকাশিত স্কোর তালিকা হালনাগাদ হয়।
স্থানীয় ডিবাগ বিল্ড — ./build-apk.sh 1.2.9 25  →  ~/workspace/your_files/sonar-gram-game/sonar-gram-v1.2.9.apk
লজিক+সেভ টেস্ট: tools/test/run-tests.sh
বিস্তারিত: docs/ARCHITECTURE.md
## ১.২.৯ · versionCode 25

**বিরতি → গ্রাম খাতা** খুলে সাত দিনের আয়-ব্যয়, ফসলপঞ্জি, পরিবারবৃক্ষ, উৎসব, গ্রামের অবস্থা, তারিখসহ ব্যাকআপ, প্রকাশিত স্কোর ও বন্ধুর গ্রাম পাবেন। কোনো গ্রামবাসীকে ছুঁয়ে ⓘ থেকে তাঁর পরিবার দেখা যায়। গ্রামের অবস্থা একই মেনু থেকে বন্ধ করুন। উৎসবের দিনে লক্ষ্য পূরণ করে উৎসবপঞ্জি থেকে পুরস্কার নিন।

১২৮×৯৬ মানচিত্রে প্রতি পুরোনো ঘরের জায়গায় ২×২ ছোট টাইল। পুরোনো স্থাপনা তাদের আগের জমি রাখে। নতুন বাজার ৫×৫, ঘর ৩×৩। হাতুড়ি চাপার আগে সবুজ বা লাল চিহ্ন, খরচ ও বাধার কারণ দেখুন। পুরোনো গ্রামে যাওয়ার আগে সেভ রপ্তানি করে রাখলে আলাদা কপি থাকবে।

**Pause → Village desk** opens the forecast, seed guide, families, festival rewards, map conditions, dated backups, leaderboard and visits. Tap a resident and choose Info → Family tree. The conditions layer shows the number of shoppers, canal silt percentages and reasons for blockages. Open a visit file or paste a VIS9 code, pan and pinch, then use Return or Android Back. Your village stays paused. Visits contain an anonymised map snapshot. Score codes include population, reputation, cash and unlocks. Checksums detect accidental edits. They do not authenticate scores or players. Publication is manual. Deploy sonar-gram/leaderboard.json alongside config.json or set the optional HTTPS leaderboardUrl in the remote config. The example row is illustrative.

### বিল্ড ও পরীক্ষা

JDK 17, Kotlin 1.9 বা সমতুল্য কম্পাইলার, Android SDK platform 34 ও build-tools 34.0.0 স্থানীয় স্ক্রিপ্টে ব্যবহৃত হয়। Gradle প্রকল্পের compileSdk 36। গ্রাফিক্স ও আবহ তৈরিতে Python 3, NumPy, SciPy, Pillow দরকার। সোর্স প্যাকেজে কম্পাইলার, সইয়ের চাবি ও তৈরি হওয়া বড় ছবি/শব্দ নেই। স্ক্রিপ্টে চাবির পাসওয়ার্ড রাখবেন না। সোর্স প্যাকেজের স্ক্রিপ্টে apksigner প্রয়োজনমতো টার্মিনালে তা চাইবে।

    python3 tools/village_assets.py
    ./tools/test/run-tests.sh
    ./build-apk.sh 1.2.9 25

The test and manual build scripts regenerate missing assets. Run the generator once before a separate Gradle build. The source archive supports kotlinc on PATH. Supply the signing file locally for a signed manual build. The test harness needs no key. A matching update signature requires the original signer.

**গল্পের জার্নাল → ম্যাপের গল্প** খুলে বর্তমান অধ্যায়, কাজের হিসাব ও আগের পাতাগুলো পড়ুন। নয়টি গ্রামে ছয়টি করে অধ্যায়। সংলাপে পথ বেছে নিলে পরের কাজ ও সমাপ্তি বদলাবে। শেষ পাতাটি পড়ে বন্ধ করলে একবার বিশেষ পুরস্কার মিলবে।

**Story Journal → Map story** shows the active goal and pages you can reread. Each of the nine villages has six chapters. Choose a route in dialogue to change a task and the ending. Dismiss the final page to collect its one-time reward.

প্রোমো কোড SABBIR74 (+৯৯৯৯ টাকা), SABBIR (+২২২২ টোকেন) ও SABBIR24 (+২০০০ কাঠ) বারবার ব্যবহার করা যায়। কাঠের সীমা ১০,০০,০০০। ২০০০ কাঠের জায়গা না থাকলে জায়গা করে আবার চেষ্টা করুন। SONAR500, CHOR2026, UTSAB750, BONNA1000, SONARCHOR, NOTUNGRAM, HAATBAZAR ও BORSHABONDHU একবার করে।

☰ মেনু → কর্মী থেকে দৈনিক মজুরিতে খেত, খামার, বাজার, মাছ ও কাঠের জন্য শুরুতে ৫ জন করে রাখুন। প্রতি সম্পূর্ণ বাড়িতে প্রতি পদে ১টি করে জায়গা বাড়ে, সর্বোচ্চ ১০ জন। কর্মীর বিবরণ দেখতে তাঁকে ছুঁয়ে পাশের ⓘ চাপুন। খাল পার হতে দুই শুকনো পাড়ের মাঝে সেতু বসান।

Open Menu → Workers to hire five workers per role plus one per completed house, up to ten. Tap a worker and then the side ⓘ for details. Build a bridge between dry banks to cross a canal.

- **পথ → সেতু** বেছে খাল বা নদীর মুখোমুখি দুই শুকনো পাড়ের মাঝের জলটাইল চিহ্নিত করুন। 🔨 চাপলে ১৮০ টাকা ও ২৪ কাঠ কাটবে।
- **পানি → ছোট নৌকা কেনা** দিয়ে সচল খালে ৪৫০ টাকায় নৌকা কিনুন। **খালে পণ্য পাঠান** বেছে একটি খাল চিহ্নিত করে 🔨 চাপুন। অন্য জলটাইলের পাশে তৈরি বাজার বা ঘাট চাই। ভাড়া ১০ টাকা। বাড়তি ৫ ধান পৌঁছালে যাত্রার সময়কার একক দরের ৬ গুণ পাওয়া যায়। সেতুর নিচ দিয়ে নৌকা চলে। মাঝপথে খাল বন্ধ হলে একই চালান বিনা খরচে আবার পাঠান।
- **বাণিজ্য → মুদি দোকান** বানাতে ৩২০ টাকা ও ৩৬ কাঠ লাগে। দিনে ২৪ টাকা আয়। প্রতি আপগ্রেডে ১২ টাকা বাড়ে। তৈরি বাজার ও মজুরি পাওয়া বাজারকর্মী থাকলে প্রতি দোকানে আরও ১২ টাকা মেলে। চা দোকান ও বাজারও বাণিজ্যে পাবেন।

Mark the tile and tap 🔨 to confirm. **Routes → Bridge** costs ৳180 and 24 wood. **Water → Buy small boat** costs ৳450. Use **Send by canal** to ship five surplus rice from a flowing canal to another water tile beside a market or jetty. Freight costs ৳10 and delivery pays six times the launch unit price. Relaunch interrupted cargo for free. **Trade → Grocery shop** costs ৳320 and 36 wood. Each shop earns ৳24 daily plus ৳12 per upgrade and ৳12 with a paid market worker and a finished market. Repeat SABBIR24 for 2,000 wood when there is room under the 1,000,000 limit.

## গুদাম, গ্রামের সময় ও হাট

- **☰ মেনু → গুদাম** খুললে পণ্য, পরিমাণ, একক দর, সারির মূল্য ও মোট মজুদমূল্য দেখা যায়। তালিকা আঙুল দিয়ে টানুন। নিচে আলাদা বন্ধ বোতাম। গুদাম ভবন না থাকলেও তালিকা খোলা যায়। খেলোয়াড়ের ১২ ফসলসহ ১৫ পণ্য, ৮টি দোকানের পণ্য ও সরবরাহের ৭ পণ্যের গুদাম, স্টল ও পথের হিসাব আলাদা। শূন্য পরিমাণও দেখা যায়।
- **গতি** থামা, ১× ও ৩×। ১× গতিতে বাস্তব ১ মিনিটে গ্রামের ১ ঘণ্টা, এক দিন ২৪ মিনিট। গ্রীষ্মে সকাল ৫টা থেকে সন্ধ্যা ৭টা পর্যন্ত আলো, শীতে সকাল ৭টা থেকে বিকেল ৫টা। ৩× গতিতে এক দিন ৮ মিনিট।
- **প্রতি রবিবার হাট** বসে তৈরি বাজারে। সকাল ৮টা থেকে ক্রেতা-বিক্রেতা আসেন। দৈনিক স্বয়ংক্রিয় বিক্রিসীমা দ্বিগুণ, কর্মী একবারে ৬-এর জায়গায় ৯ একক পর্যন্ত বিক্রি করেন। দোকানের পণ্য ও নৌকার আমদানিতে ১০% ছাড়। ঘাট থাকলে সেদিন বাণিজ্য নৌকা মেলে। **মেনু → বাজার → নৌকা** থেকে ৮ ধরনের পণ্য কেনা ও ৬ ধরনের পণ্য বিক্রি করা যায়। বাজারের চারপাশের প্রতি খোলা পথে মুদি দোকানপিছু আরও ২ টাকা আয় হয়।

**Menu → Warehouse** lists stock, current unit prices, line values and total value, including zero quantities. Scroll for all 44 rows. Village goods, shop items and the supply chain have separate balances. Boat contracts appear separately. No building is required.

At **1×**, one real minute advances an hour. A full day takes 24 minutes, or 8 minutes at **3×**. Daylight runs from 05:00 to 19:00 in summer and 07:00 to 17:00 in winter. Pause stops the clock.

**Sunday haat** starts drawing shoppers at 08:00. Automatic sales capacity doubles and a market worker sells up to nine surplus units per batch. Shops and boat imports offer 10% off. A jetty brings a trading boat. Use **Menu → Market → Boat** for eight imports and six exports. Each open approach to the market adds ৳2 per grocery shop that day.

## গ্রামজীবন ও বাণিজ্য / Village life and trade

- **বাণিজ্য** থেকে মাছের বাজার (৩৮০ টাকা, ৪০ কাঠ), মাংসের দোকান (৩৬০ টাকা, ৩৮ কাঠ) ও কাপড়ের দোকান (৪২০ টাকা, ৪২ কাঠ) বসান। বিক্রির জন্য যথাক্রমে বাড়তি মাছ, গরু বা ছাগল থাকা খামারের সরবরাহ এবং দোকানের কাপড় লাগে। বাজারকর্মী বিক্রিপিছু ১০ টাকা বাড়ান। প্রতিটি দোকান দুইবার উন্নয়ন করা যায়।
- **সেবা → খেলার মাঠ** বানাতে ২০০ টাকা ও ১৬ কাঠ। বিকেলে শিশুরা মাঠে বল খেলে। গ্রামবাসী বাজার থেকে ঝুড়ি মাথায় বাড়ি ফেরেন। ভোরে নলকূপে পানি তোলা, পুকুরপাড়ে কাপড় ধোয়া, জেলের জাল টানা ও নবান্ন দেখতে সময় মিলিয়ে কাছে জুম করুন।
- **মেনু → বাজার → নৌকা** থেকে ঘাট দিয়ে তিন প্রতিবেশীর সঙ্গে ৩ একক করে আমদানি বা রপ্তানি করুন। চুক্তি করলে প্রতি মাসের ৫ ও ২০ তারিখে নৌকা পাঠানোর চেষ্টা হবে। বর্ষা ও বন্যায় ক্ষতির ঝুঁকি বাড়ে। মজুরি পাওয়া বাজারকর্মী ঝুঁকি ৪ শতাংশ পয়েন্ট কমান। **গুদাম** তালিকার শেষে নৌবাণিজ্যের মোট নগদ হিসাব ও শেষ ১৬টি লেনদেন আছে। আমদানির পণ্যমূল্য আলাদা থাকে।

**Trade** includes fish, meat and cloth stalls. Each needs supplies and can be upgraded twice. A paid market worker adds ৳10 per sale. Build a **Playground** under **Services** for ৳200 and 16 wood. Watch afternoon ball games, shoppers with head baskets, net fishing, seasonal farm work and the Nabanna gathering.

With a jetty, open **Menu → Market → Boat** to trade three units at a time with three neighbours. Sign one agreement for automatic export attempts on days 5 and 20. Check freight, buying and selling quotes, monsoon risk and the effect of a market worker. **Warehouse** shows the last 16 transactions and lifetime cash totals for each village. Stock received is valued separately.

## ১.২.৯ প্রকাশের উপকরণ

[স্টোরের প্রস্তুতি](store/RELEASE.md) · [দুই ভাষায় বিবরণ](store/LISTING.md) · [১.২.৯-এর পূর্ণ প্রতিবেদন](GPT-V129-REPORT.md)

দৈনিক ৫–৫০, মূল লক্ষ্য পূরণে ২৫, অর্জনে ১০, পঞ্জিকার উৎসবে ১৫, রপ্তানির টাকা নিয়ে নৌকা ফিরলে ৫ টোকেন। ডেটা ফোনে থাকে। অন্য ফোনে নেওয়ার জন্য সেভ রপ্তানি করে রাখুন।

পরীক্ষায় JDK 17, Kotlin ও Python 3 লাগে। আইকনের PNG ফাইলগুলো প্রকল্পে আছে। প্রতিবার তৈরির দরকার নেই।
