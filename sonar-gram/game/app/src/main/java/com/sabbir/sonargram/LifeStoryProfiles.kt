package com.sabbir.sonargram

/** Each record is a bilingual biography in six chronological scenes. */
internal object LifeStoryProfiles {
    val all: Map<String,Pair<String,List<Words>>> by lazy {
        (visitors + residents + field + farm + market + fish + wood).flatMap { group ->
            // Records start with a name line, then six independently translated scenes.
            group.trimIndent().trim().split("\n\n").map { block ->
                val lines = block.lines()
                require(lines.size == 7) { "Biography length for "+lines.first() }
                val (bn,en) = lines.first().split('|',limit=2)
                bn to (en to lines.drop(1).map { line ->
                    val (b,e) = line.split('|',limit=2)
                    Words(b,e)
                })
            }
        }.toMap()
    }

    private val visitors = listOf("""
বীণা দাস|Bina Das
জন্মের পর বীণার ওজন বাবা পাটের দাঁড়িপাল্লায় মেপেছিলেন। পরে সে একই পাল্লায় ভেজা পাট শুকিয়ে কত হালকা হয় তা লিখে রাখে।|Her father weighed newborn Bina on the jute scales. Years later she used the same pans to track how much weight the jute lost as it dried.
আড়তের সিঁড়ি ভেঙে গেলে সে বাটখারায় দড়ি বেঁধে নদীর পাড় মাপল। প্রতিদিনের মাপ বাইরে টাঙাতে বাবা প্রথমে রাজি হননি।|After the depot steps fell, she used a scale weight to plumb the eroding bank. Her father initially opposed posting the readings outside.
ঘাট সরানোর সময় বীণা রাতের মাঝিদেরও ডাকলেন। তাঁদের দেখানো বাঁকে পাট আর মাছ নামানোর আলাদা পথ হলো।|When moving the wharf Bina consulted the night boatmen. The bend they picked had room for separate jute and fish lanes.
বিয়ের চালের বস্তায় ভুল করে আড়তের সিল পড়ল। দুজনে দাগ তুলে সংসারের হিসাব ঘাটের দলিল থেকে আলাদা করলেন।|A depot stamp landed on the wedding rice. They washed it off and agreed to keep the household accounts separate from the wharf ledger.
শিশু বাটখারা চাইলে বীণা তাকে দুই জোয়ারের মাপ নিতে পাঠালেন। খাতায় শিশুটিই প্রথম জল আর জমির দাগ আলাদা করল।|When her child asked for the weight, Bina sent them to measure two tides. Their entry was the first to distinguish the water mark from the land mark.
শেষ বয়সে বীণা আর কিনারায় যান না। খাতায় পুরনো আড়তের ছবি এঁকে নতুন দোকানিদের ঠিকানা লিখতে দেন।|In her last years Bina left the edge to others. She drew the old depot in her book and had the new shopkeepers add their addresses.

ময়না বেগম|Moyna Begum
ময়নার দোলনার পাশে বাজার থেকে ফেরত শাপলা থাকত। মা নরম ডাঁটা রান্নায় নিতেন আর ময়না শক্তগুলো দিয়ে বাঁশি বানাত।|Unsold water lilies lay beside Moyna's cradle. Her mother cooked the tender stems and Moyna made whistles from the tough ones.
ভাইয়ের জালে শুধু পোনা দেখে সে বিল বন্ধ করতে চাইল। এক জেলে পাতার তলা দেখানোর পর ময়না নৌকার সরু পথ আর পোনার কোণ আলাদা করল।|Seeing only fry in her brother's net, she wanted the wetland closed. A fisher showed her what hid under the leaves, so she marked out a boat lane and a nursery.
দাম বাড়লেও সে দিনে দুই আঁটির বেশি কাটল না। ঘাটতি মেটাতে শুকনো ডাঁটায় ঝুড়ি বুনে ঋণ শোধ করল।|Even when prices rose she took only two bundles a day. She covered the shortfall by weaving dry stems into baskets and paid off the debt.
বিয়ের পর বর্ষায় দুজনের নৌকা একসঙ্গে বেরোত। পালা করে চলা শুরু হলে ঝড়ের দিন অন্তত একজন ঘাটে থাকলেন।|After their wedding both boats used to leave together. Taking turns meant one of them was at the landing when the storm came.
ছোটরা সব সাদা ডাঁটা ছিঁড়ে ফিরলে ময়না শেষ অক্ষত পাতাটি দেখাল। তলায় পোনা দেখার পর তারাই পরের বার এক আঁটি কম নিল।|When the children pulled every white stem, Moyna took them to the last intact leaf. Seeing the fry beneath it made them take one less bundle next time.
হাঁটু ভিজিয়ে নামা বন্ধ হলে ময়না দূর থেকে পাতার গতি দেখেন। নতুন সংগ্রাহকদের মানচিত্রে বন্ধ মৌসুমের তারিখ তাঁর হাতেই ওঠে।|When she could no longer wade in, Moyna watched the movement of the leaves from shore. She still dates the closed season on each gatherer's map.

শ্যামল মণ্ডল|Shyamol Mondol
জন্মঘরের টিনে বৃষ্টি পড়লেই মা থালা সরাতেন। পুকুর নোনা হলে সেই থালায় ধরা পানি দিয়ে শ্যামলের বাড়িতে প্রথম চা বানানো হলো।|When rain struck the roof of Shyamol's birth room, his mother moved the plates. Once the pond turned salty they made their first tea from rain caught in a plate.
পাখির বাসার খড়ে প্রথম নালার মুখ বন্ধ হলো। মায়ের ছেঁড়া চালুনি কেটে সে মাটিতে দাঁড়িয়েই খোলা যায় এমন ছাঁকনি বানাল।|Straw from a bird's nest plugged his first gutter. He cut up an old sieve of his mother's to make a screen he could open from the ground.
ভাঁড়ার বানিয়ে সে নিজের উঠান তালা দিয়েছিল। ভোরে কলসি হাতে বৃদ্ধ প্রতিবেশীকে দেখে চাবি তিন বাড়িতে ভাগ করল।|He locked his yard after building the cistern. Seeing an elderly neighbour waiting with a pitcher at dawn made him share keys among three houses.
নতুন সংসারের প্রথম খরচ গেল পানির কলে। সঙ্গী হাত পৌঁছানোর জায়গা দেখিয়ে দিলেন আর শ্যামল নিচে সমতল পথ বানাল।|Their first household purchase was a tap. His partner pointed out where a hand could reach, and Shyamol levelled the approach.
সন্তান পাশের বাড়ির পানির স্বাদ নিয়ে প্রশ্ন করল। দুই পাত্রে সমান পানি রোদে শুকিয়ে সে সাদা দাগটা শিশুর হাতে ঘিরে দিল।|A child asked why the neighbours' water tasted different. They dried two samples in the sun, and the child outlined the white residue.
চালে ওঠার দিন শেষ হলে শ্যামল চাবির হিসাব নেন। নিজের কাজে ভুল পেলে ভাঁড়ারের গায়ে তার তারিখও লেখেন।|When his climbing days ended, Shyamol took stock of the keys. A flaw in his own work still earns a dated note on the tank wall.

তুলি আক্তার|Tuli Akter
বন্যায় তুলির খাতা শিকায় ঝুলত। জন্মের সময় যে নীল কাপড়ে তাকে জড়ানো হয়েছিল, সেই কাপড়েই প্রথম বই ধার করে আনল।|When the haor flooded, Tuli's alphabet book hung in a sling. She carried her first borrowed book in the blue cloth used to wrap her at birth.
উঁচু বাঁধে তার পাঠের দলে ধান কাটার মেয়েরা আসতে পারল না। পরের বার বই বদলের ঘাট সে কাটার দলের ফেরার পথে নিয়ে গেল।|Girls cutting rice could not attend her reading circle on the embankment. Tuli moved the next book exchange to a landing on their way home.
বইয়ের নৌকা ফুটো হলে তুলি তাক খুলে পালা করে একেক ঘাটে রেখে এল। ভ্রমণ বন্ধ থাকল একদিন, পাঠ বন্ধ হলো না।|When the library boat sprang a leak, Tuli unloaded the shelves at different landings. Travel stopped for a day while reading went on.
বিয়ের পর ঝড়ের রাতে দুজনেই সময় গুনতেন। তুলি ঘাটে দুইটি লণ্ঠন জ্বালিয়ে নিরাপদে ফেরার সংকেত ঠিক করল।|After marrying, the two used to count the minutes on storm nights. Tuli arranged to light two lanterns at the landing when she was safely back.
শিশু তাক থেকে বই নিতে গেলে নৌকা দুলে উঠল। তুলি নিচু বাক্সে বই রাখল আর শিশুদের আঁকা বইয়ের জন্য একটি খালি ঘর রাখল।|The boat rocked when a child reached for a shelf. Tuli moved the books into a low box and left a slot for books the children drew themselves.
চোখ ক্লান্ত হলে তুলি পাঠকদেরই গল্প পড়তে বলেন। নীল কাপড়ের ভাঁজ খুললে তিনি আজও প্রথম ধার দেওয়া মানুষের নাম বলতে পারেন।|When her eyes tire, Tuli asks the readers to read aloud. Unfold the blue cloth and she can still name the first person who lent her a book.

চাচা আব্দুল|Uncle Abdul
জন্মের পর আব্দুলের নাম ধানের গোলার খুঁটিতে খোদাই হল। খরার বছর সেই দাগের উচ্চতা ধরেই বাবা শেষ মজুত মাপলেন।|Abdul's name was carved into the granary post at his birth. In a dry year his father used the height of the carving to measure the last grain.
মামার বাড়ি থেকে চাল ফেরত আনতে গিয়ে সে পথে আধ বস্তা নামাল। কার মুখে খাবার গেছে, বাড়ির খাতায় সেটাও লিখে রাখল।|Bringing rice home from his uncle's, he unloaded half a sack on the way. He added the names of the people who ate it to the household book.
গোলার চাবি পেয়ে আব্দুল এক চাবি প্রতিবেশীকে দিলেন। বর্ষার মধ্যে কারও ঘরে চাল ফুরোলে মালিকের জন্য অপেক্ষা করতে হতো না।|When put in charge of the granary, Abdul gave a key to his neighbour. In the rains nobody who ran out of rice had to wait for the owner.
বিয়েতে বড় বস্তা খুলতে গিয়ে সঙ্গীর সঙ্গে ঠিক করলেন এক সের বীজ থাকবে। অতিথিদের সামনে সেই অংশটা আলাদা করলেন।|At the wedding they took a seer out of the largest sack for seed. His guests watched them set it aside before the cooking began.
সন্তান নতুন তালা কিনে আনলে আব্দুল দুটি চাবি চাইতে বললেন। কার হাতে দ্বিতীয়টি যাবে সেই নাম সন্তানই লিখল।|When his child bought a new lock, Abdul asked for two keys. He left it to the child to enter the second key holder's name.
গোলার সিঁড়ি উঠতে পারেন না বলে আব্দুল নিচে বসেই চালের শব্দ শোনেন। তাঁর নামের দাগটা এখন মজুতের বদলে স্কুলের শিশুরা মাপে।|Abdul listens to the grain from below now that he cannot climb the stairs. Schoolchildren still measure the carved line that bears his name.

মামা সোলায়মান|Uncle Solaiman
সোলায়মানের জন্মের আগে মা তালের পাখা বুনেছিলেন। সে ঘুম না এলে সেই পাখার ছায়ায় আঙুল ঢুকিয়ে ফাঁক গুনত।|His mother wove a palm fan before Solaiman was born. On sleepless nights he held his fingers up to the gaps in its shadow.
হাটে প্রথম পাখা বেচতে গিয়ে হাতলের বাঁশ ভেঙে যায়। টাকা ফেরত দিয়ে সে সন্ধ্যায় ফিরে আসে শক্ত বাঁশ বেছে নেওয়া শিখতে।|The handle broke on his first fan at market. He gave the money back and came home that evening to learn to choose stronger bamboo.
ঝড়ে বিদ্যুৎ না থাকলে সোলায়মান চিকিৎসাঘরে পাখা পৌঁছে দিলেন। দোকানে কম পড়েছিল বলে পরের সপ্তাহে তরুণদের সঙ্গে পালা করে বুনলেন।|When a storm cut power, Solaiman took his fans to the clinic. To restock his stall he organised a weaving rota with young neighbours.
নতুন ঘরে জানালা কোন দিকে হবে তা নিয়ে দুজনের মত মেলেনি। পাখা হাতে দুপুর কাটিয়ে সন্ধ্যায় বাতাসের দিক মেপে তাঁরা জায়গা ঠিক করলেন।|The couple disagreed on which wall would take the window. After spending a hot afternoon with their fans, they tested the evening breeze together.
ছেলের হাতল ছোট হয়ে গিয়েছিল দেখে সোলায়মান সেটি নিজের জন্য রাখলেন। ছোট হাতের জন্য পরে তাঁর দোকানে আলাদা মাপ চালু হলো।|His son's handle came out short, so Solaiman kept it for himself. His shop later offered a separate size for small hands.
আঙুলে ব্যথা হলে তিনি পাতার সঠিক দিকটা শুধু দেখিয়ে দেন। মায়ের পাখাটি খুলে কেউ মাপ নিতে চাইলে এখনও খুশি হন।|When his fingers hurt, he points out which way the leaves lie. He is still pleased when someone unfolds his mother's fan to take its measurements.

খালা রোকেয়া|Aunt Rokeya
শৈশবে রোকেয়া মাটির পুতুলের জন্য ধানের খড়ে ঘর তুলত। প্রথম ঝড়ে পুতুল ঠিক রইল, কিন্তু দরজার দিকটা বুঝতে সে পরের ঘর উল্টে দিল।|Childhood Rokeya built straw houses for her clay dolls. The dolls survived the first storm, but she reversed the next doorway to learn where the rain came in.
ঝড়ের পর ছেঁড়া চালা মেরামত শিখতে সে গ্রামের ছুতারের সঙ্গে গেল। নিজের উঠানের চেয়ে আগে বিধবার ঘর ধরতে বলেছিল।|After a storm she tagged along with the village carpenter to learn roof repairs. She asked to start at a widow's house before doing her own yard.
রোকেয়া বর্ষার আগে নালা পরিষ্কারের দিন রাখলেন। যারা কাজে আসতে পারত না তাদের ঘরেও পানি কোথা দিয়ে যায় তা দেখে গেলেন।|Rokeya set a day to clear drains before the rains. She still inspected the outlets of households whose residents could not attend.
বিয়ের পর জিনিস রাখার ঘর কোনটি হবে ঠিক করার সময় সে পুরনো খড়ের ঘরের কথা বলল। দুইজনেই শুকনো দিকটা প্রতিবেশীর ধার দেওয়া জিনিসের জন্য রাখলেন।|When they chose a store room after marrying, she told the story of her straw houses. They saved the dry side for things borrowed from neighbours.
শিশুটি নিজের পুতুলের ঘরে দুই দরজা বানাল। রোকেয়া হাতে বৃষ্টির জল ফেলে দেখালেন কখন কোনটা বন্ধ করতে হয়।|Her child made two doors for a dollhouse. Rokeya poured rainwater by hand to show which one to shut at different times.
শেষ বয়সে তিনি নতুন ছাউনি দেখতে গিয়ে মইয়ের বদলে বারান্দায় বসেন। মিস্ত্রির ছেলেমেয়েরা দৌড়ে এসে তাঁকে বলে প্রথম ফোঁটাটি কোথায় পড়ল।|In old age she inspects a new roof from the veranda. The carpenter's children run back to tell her where the first drop landed.

ফুপু জাহানারা|Aunt Jahanara
জাহানারার জন্মের দিন গানের আসর ছিল পাশের উঠানে। গান দূরে সরে গেলে দাদি তার কানে একই সুরের শেষ লাইন গাইতেন।|A song gathering was under way next door when Jahanara was born. Whenever the song drifted out of earshot, her grandmother sang the last line to her.
প্রথম মেলায় সে কথা ভুলে থেমে গেল। দর্শকেরা শেষ লাইন ধরলে সে জেনেছিল সুর মনে রাখার কাজটা একার নয়।|At her first fair she forgot the words and stopped. The audience supplied the last line and she realised she didn't have to hold the song alone.
নৌকায় গানের দল নিতে গিয়ে জাহানারা মজুরি নিয়ে দর করলেন। মাঝির খাবার আর শিক্ষানবিশের ভাড়া লিখিত হলে তবেই গান গাইতে উঠলেন।|Booking a boat for her singers, she bargained for the crew too. She did not board until the boatman's supper and the apprentice's fare were on paper.
বিয়ের গান বাছতে সঙ্গীর মায়ের সুর সে চেনে না। নিজের দলের গান কমিয়ে এক সন্ধ্যা তাঁর কাছে সুরটা তুলে নিল।|She did not know her partner's mother's wedding tune. She shortened her own set and spent an evening learning it from her.
সন্তান গ্রামের বদলে শহরের সুর ধরেছিল। জাহানারা দুটো সুরে একই কথা বসিয়ে একসঙ্গে গাওয়ার উপায় বার করলেন।|Her child preferred a city tune. Jahanara set the same words to both melodies and found a way to sing them together.
কণ্ঠ পাতলা হলে তিনি প্রথম স্তবকটুকু ধরেন। খোলা দরজার ওপাশে কেউ বাকি লাইন ধরলে তিনি বাকিটা শোনেন।|With her voice thin she starts just the first verse. When someone beyond the open door takes up the song, she lets herself listen.

চাচি সালেহা|Aunt Saleha
শৈশবে সালেহা পোড়া হাঁড়ির গায়ে কালি দিয়ে নকশা করত। দিদি একদিন হাঁড়ি ঘুরিয়ে দেখালেন ভুল রেখাটাই ঢাকনার মাপ বলছে।|As a child Saleha drew in soot on cooking pots. Her sister turned one round and showed how an awkward line gave away the lid size.
প্রথম কুমোরের চুল্লিতে পাতলা হাঁড়িগুলো ফেটে গেল। প্রান্ত কুড়িয়ে সে শিখল গরম পেতে পাত্রের দূরত্বও রাখতে হয়।|Her first thin pots cracked in the kiln. Gathering the rims taught her to leave space between vessels so heat could reach them evenly.
হাটে সালেহা ফাটা কলসি বদলের দিন রাখলেন। কিছু লোক খালি হাতে ফিরত, তাই ফেরত কলসির মাটি দিয়ে ছোট পাত্র বানিয়ে দিলেন।|Saleha held an exchange day for cracked pitchers. When people came back empty-handed, she used the reclaimed clay to make small vessels for them.
বিয়ের পরে দুই ঘরের থালা মিলিয়ে একটারও ঢাকনা মিলল না। দুজনে সব মাপ নিলেন আর একই মাপে এক সারি ঢাকনা বানালেন।|Neither household brought matching lids to the marriage. They took measurements together and made a row of lids in shared sizes.
সন্তান মাটির বাটি বাঁকা করে বসালে সালেহা তাতে পানি ভরে দেখলেন। পানি থাকল বলে সেটিকেই চুল্লির মাঝখানে জায়গা দিলেন।|When her child made a lopsided bowl, Saleha filled it with water. It held, so she gave it the centre spot in the kiln.
চাকা ঘোরানো অন্য হাতে গেলেও পোড়ার শব্দ তিনি শোনেন। ফাটা হাঁড়ির ছোট টুকরা দিয়ে বারান্দায় এখনো নকশা সাজান।|Someone else turns the wheel now, but she still listens to the firing. Broken sherds make the mosaic on her veranda.

মামি নাজমা|Aunt Najma
নাজমার কাপড়ের দোলনার গিঁট খুলে গেলে বাবা গামছায় আরেকটি গিঁট দিলেন। ছোটবেলায় সে দুই গিঁটের ছবি এঁকে রাখত।|When Najma's sling loosened, her father added a second knot to the towel. As a child she kept a drawing of both knots.
বোনা গামছার কিনারা ছোট হয়ে গেলে সে কেটে নতুন করে শুরু করল। তাঁতি তাকে ভুল অংশ আলাদা রঙে বুনে ছোট গামছা বিক্রি করতে শেখালেন।|When the hem of a towel came up short, she cut it off. A weaver taught her to finish the mistake in another colour and sell it as a smaller towel.
নাজমা হাটের আগে মজুরি ঠিক করে তাঁত বসালেন। একজন সহকারী পড়তে পারেন না বলে নকশার পাশে দিনের হিসাব দাগে লিখলেন।|Najma agreed wages before setting up the loom for market. When a helper couldn't read, she logged the workdays as strokes next to the pattern.
বিয়ের পরে তাঁতের শব্দে ঘুম ভাঙার অভিযোগ শুনে দুজনে সময় পাল্টালেন। ভোরের বদলে পশ্চিমের আলোতেই নাজমা সুতো ধরলেন।|After marrying she heard that the loom woke her partner. They changed the hours, and Najma began threading it by western light instead of dawn.
শিশু রঙের ফারাক বোঝাতে কাপড়ে সিঁড়ি এঁকেছিল। নাজমা সেই নকশাকে মেলার গামছায় নিলেন আর শিশুটির নাম পাশে লিখলেন।|Her child drew a staircase to explain a change of colour. Najma put it into the fair towel and wrote the child's name beside the design.
শেষ দিকে তিনি শুধু সুতো বাছেন। পুরনো দোলনা খুলে গ্রামের কাউকে গিঁট শেখালে এখনও দুটোই শেখান।|She chooses thread now and leaves the weaving to others. Whenever she unfolds the old sling to teach a knot, she teaches both.

দাদা ইসমাইল|Grandfather Ismail
ইসমাইলের জন্মঘরের বাঁশে ছিল পাখির গর্ত। ভোরে ডাক শুনে সে বাইরে আসত, আর বড়রা তখন খেতের বীজ বের করতেন।|A bird nested in the bamboo of Ismail's birth room. As a child he came outside at its dawn call when the adults were taking seed to the fields.
প্রথম জ্যোৎস্নায় পাখি ধরতে গিয়ে সে বাসা খালি দেখে ফিরল। পরের বার খালি হাতে গিয়ে ডিম ফুটতে দেখল।|He went out by moonlight to catch a bird and found the nest empty. Returning without a trap, he got to see eggs hatch.
বাঁশ কাটার কাজ নিলে ইসমাইল দাগ দিয়ে বাসাওয়ালা বাঁশ বাঁচালেন। যে বাড়িতে খুঁটি কম পড়ল সেখানে আগে নিজের বাগান থেকে দিলেন।|As a bamboo cutter Ismail marked the canes with nests to spare them. When a household came up a post short, he supplied one from his own grove.
বিয়ের ছাউনি তুলতে সঙ্গী জানালার পাশে বাঁশ রাখতে বললেন। বাসার ডাকের জন্য সেখানে পাতাগুলোও রেখে দিলেন।|While raising their wedding shelter, his partner wanted a cane beside the window. They saved the leaves there too, so they could hear the nest.
সন্তান গর্তটা বন্ধ করতে কাপড় এনেছিল। ইসমাইলকে সঙ্গে নিয়ে সে অচিরেই দেখল কীভাবে পাখি বৃষ্টিতে নিজের ঠাঁই বদলায়।|His child fetched cloth to plug the hole. Watching with Ismail, they soon learned how the bird changes its perch as rain comes in.
চোখ ঢুললে ইসমাইল আর গাছ দেখেন না। দরজায় বসে বাসার ডাক শুনে নাতিদের বলে দেন কোন বাঁশটা এ বছর কাটবে না।|When his sight dimmed, Ismail stopped inspecting the grove. From the doorway he listens for nests and tells the grandchildren which cane to spare.
""", """
নানি ফরিদা|Grandmother Farida
ফরিদার জন্মের গল্পে সব সময় পোড়া দুধের গন্ধ থাকত। বড়রা কথা বলতে ব্যস্ত ছিল বলে দুধ উথলেছিল, আর সে শুনে প্রতিবার নতুন প্রশ্ন করত।|The story of Farida's birth always smelled of burnt milk. The adults were so busy talking that the milk boiled over, and Farida asked a new question at every telling.
প্রথম ভ্রমণে সে ফেরার পর গল্পের শেষে নিজের ভুল স্বীকার করল। ছোট বোন তখন উঠে গিয়ে নদীর নামটাও ঠিক করে দিল।|Back from her first trip she put her own mistake into the story. Her younger sister stood up and corrected the name of the river too.
ফরিদা নৌকার যাত্রীদের স্মৃতি লিখে রাখতেন। যার বাড়ি হারিয়েছে তার আগের ঠিকানার পাশে নতুন ঠিকানাও লিখিয়ে নিলেন।|Farida wrote down ferry passengers' memories. Anyone whose house had been lost was invited to dictate the new address next to the old one.
বিয়ের পরে স্বামী বললেন একটি ঘটনার বর্ণনা তিনি অন্যভাবে শুনেছেন। ফরিদা খাতা উল্টে তাঁর বয়ানটি আলাদা পাতায় জুড়ে দিলেন।|After the wedding her husband said he'd heard a particular story differently. Farida turned the book over and gave his account its own page.
সন্তান খাতায় একটি গ্রামের নাম কাটতে চাইছিল। দুজনে আধ দিন খুঁজে প্রাক্তন মাঝির কাছে গিয়ে দুই বানানের কারণ জানতে পারলেন।|A child wanted to strike out a village name. After half a day of searching they found an old boatman who explained both spellings.
বয়সে ফরিদা নিজের লেখা পড়ে উঠতে পারেন না। গল্প বলা থামে না, কারণ কচিরা পালা করে দুই দিক থেকেই খাতা পড়ে শোনায়।|Farida can no longer read her own writing. The stories go on because the children take turns reading from both ends of her book.

পাইকার হানিফ|Hanif
হানিফ জন্মেছিল গুড়ের ভাঁড়ভরা ঘরে। সে হাঁটতে শিখে ভাঁড়ের শব্দে বোঝার চেষ্টা করত কোনটি খালি, একটি উল্টে দেওয়ার পরে শুরু করল কান পেতে।|Hanif was born in a room full of molasses jars. Learning to tell full jars by their sound, he overturned one and thereafter put his ear against the clay.
প্রথম গুড়ের চালানে ঢাকনা ফেটে গেলে সে শুধু লাভের অঙ্ক কেটেছিল। ক্রেতা ফিরিয়ে দেওয়ার পর মাটির খরচও নিজের খাতায় তুলল।|When a lid cracked on his first shipment, he crossed out only his margin. After the customer returned it, he entered the cost of the clay as well.
হাট বদলানোর সময় হানিফ একদিন কোন গুড় কোথা থেকে এসেছে জেনে দাম দিল। মিশ্র গুড়ের ভাঁড়ে সেদিন থেকেই আলাদা দাগ পড়ল।|When changing markets, Hanif spent a day checking where the molasses came from before naming a price. Mixed batches have carried their own mark ever since.
বিয়ের দিনে দুজন প্রতিটি ভাঁড় খুলে না দেখে অতিথিদের দিলেন। পরের বার নিজের ঘরের জন্যও উৎপাদকের নাম জানতে চাইলেন।|On their wedding day they served from jars without opening each one first. Next time they asked the producer's name even for their own household jar.
শিশুটি খালি ভাঁড় নিয়ে ঢোল বাজালে সে থামাল না। তালের ফারাক থেকে ভাঙা ভাঁড় চিনে দুজনে সেই ভাঁড়ে গাছ লাগাল।|When a child drummed on jars he let them play. Picking out a cracked one by its tone, they planted a tree in it.
কানে কম শোনেন বলে হানিফ এখন ঢাকনার সিল হাতে মেলান। চোখ বুজেও কোন গ্রাম কী চিহ্ন কাটে বলতে পারেন।|With poor hearing Hanif checks the lid seals by touch. He can still name a village from its carved mark with his eyes shut.

ব্যবসায়ী রশিদ|Rashid
রশিদের জন্মের কাপড় কেনার সময় দোকানি শেষ হাতটা বিনা দামে দিয়েছিলেন। সে বড় হয়ে দেখল ওই শেষ হাতেই শিশুর কম্বলটা পুরো হয়েছিল।|The seller threw in the last handspan of cloth when Rashid was born. He later learned that the extra length finished his baby blanket.
কাপড়ের প্রথম চালান ভিজে সঙ্কুচিত হলে সে পুরনো দর নিল না। নতুন মাপ নিয়ে কাটার টুকরাগুলো ছোট দোকানে ছাড়ল।|Rain shrank the cloth in his first consignment. He set aside the old prices, took new measurements and offered the cut pieces to small stalls.
হাটে কাপড় মাপার খুঁটি সে কাউন্টারের সামনে রাখল। ক্রেতা নিজেদের কাপড় মাপলে সে দামের অঙ্ক পড়ে শোনাত।|He put the measuring stick on the customers' side of the stall. They measured their own lengths and he read out the price calculation.
বিয়ের পরে দুজনের রঙের পছন্দ মিলল না। পুরো পর্দা বদলানোর আগে তারা দুই রঙে দুই পাড় সেলাই করলেন।|Their choices of colour didn't agree after the wedding. Before replacing the whole curtain they sewed its two hems in different colours.
সন্তান দাম লেখার কার্ড উল্টে ছবি এঁকেছিল। দোকানে সে ছবি রেখে রশিদ পাশে কাপড়ের আসল দৈর্ঘ্যও লিখলেন।|His child turned a price tag over and drew on it. Rashid kept the picture on display and wrote the actual cloth length beside it.
হাতে মাপ ধরে না বলে রশিদ এখন খুঁটি দেন ক্রেতাকেই। শেষ হাতটা কার কাজে লাগবে সে কথা ছোটদের কাছে শুনতে চান।|When his grip weakened Rashid left the stick with the buyer. He asks the young ones what they will use the last handspan for.

পাইকার বাবুল|Babul
বাবুলের জন্মের খবর পৌঁছাল ডিমের ঝুড়িতে চিঠি দিয়ে। বড় হয়ে সে দেখত ঝুড়ির তলায় খড় বদলালে ফেরার পথের ডিম কম ভাঙে।|News of Babul's birth arrived in a letter tucked into an egg basket. Growing up he found that fresh straw meant fewer eggs cracked on the return trip.
রাস্তার প্রথম ধাক্কায় সে অক্ষত ডিমগুলো সামনে সাজিয়েছিল। পরের হাটে ভাঙা ডিমের দায় দর বলার আগেই নিজের বলে লিখল।|After his first rough ride he put the intact eggs at the front. By the next market he was declaring the breakages as his own loss before quoting a price.
ঝুড়িগুলো গুনতে বসে বাবুল হাঁসপালকদের একই মাপের ঝুড়ি দিলেন। ছোট পাল নিয়েও যার আসা হয়, তার জন্য অর্ধেক ভরার দাগ রাখলেন।|Babul gave the duck keepers baskets of a standard size. He added a half-full mark for people bringing eggs from smaller flocks.
বিয়ের পথে বরযাত্রীরা ঝুড়ি ভাঙলে দুজনে অতিথিদের ভাগ ছোট করলেন। যে বাড়ির ডিম ছিল তাঁদের দাম ঠিকই মিটল।|When the wedding guests broke the basket on the way, the couple reduced the portions. They still paid the household that supplied the eggs in full.
শিশু খড়ের বদলে পাতা দিয়ে ঝুড়ি সাজাতে চাইল। দুজনে দুই ঝুড়ি নিয়ে পুরো পথ হেঁটে ভাঙা ডিম গুনলেন।|A child wanted to line the basket with leaves. They walked the whole route with two baskets and counted the eggs that broke in each.
ঝুড়ি বহন ছেড়ে বাবুল এখন বাঁশের বেঞ্চে হিসাব মিলান। যে চালান অক্ষত আসে তার খড় তিনি পরের নতুন ঝুড়ির জন্য রাখেন।|Babul checks accounts from a bamboo bench now. When a consignment arrives intact, he saves its straw for the next new basket.

হাট:হালিমা|Halima
জন্মের পর হালিমা মাটির চালুনির শব্দে ঘুমাত। বড়রা তার জন্য আলাদা খেলনা আনলেও সে হাঁড়িতে বৃষ্টির পানি গুনতে চাইত।|As a baby Halima slept to the sound of the pottery sieve. Even when the adults brought her toys she wanted to count drops in the cooking pot.
কিশোরী হালিমা প্রথম বাজারে ডাল আর চাল আলাদা পুঁটলিতে আনল। ভুল দোকানে নেমে যাওয়া সত্ত্বেও সে পথ জেনে অন্যদেরও ফিরিয়ে নিল।|At her first solo market she bought rice and lentils in separate bundles. When she got off at the wrong stall she found the way back and guided two others.
হাটে হালিমা ওজনের পাশে পণ্যের উৎস জিজ্ঞেস করেন। অচেনা কৃষকের শুকনো ডাল নিয়ে রাঁধলেন আর পছন্দ হলে পরের হাটে ফেরার কথা দিলেন।|Halima asks where things are grown as well as what they weigh. She cooked an unfamiliar farmer's lentils and promised to return the next market if they were good.
বিয়ের ভোজে আলাদা দুটো হাঁড়িতে ডাল বসিয়ে দুই পরিবারকে নিজেদের মাপ রাখতে দিলেন। শেষে রাঁধার মসলা দুজনের ঝুলি থেকেই এল।|They put on two lentil pots for their wedding so each family could cook its own measure. The spices came from both their bags.
ছোটরা হাট থেকে ফেরার পথে ফুল তুলে পুঁটলি ভরেছিল। হালিমা খাবার মেপে বাকি জায়গা ফুলের জন্যই রেখে দিলেন।|The children packed their market bags with flowers on the way home. Halima measured out the food and saved the spare room for the flowers.
চলার শক্তি কমলে সে প্রথম দোকানে বসে তালিকা পড়ে। গ্রামের কিশোরেরা নিয়ে যাওয়ার আগে দাম আর জিনিসের নাম তার সঙ্গে মেলায়।|When walking became harder she read her list at the first stall. Village teenagers read back the item and price before carrying it home.

হাট:সাজু|Saju
শিশু সাজু দুপুরে বাঁশের চিকের আলোয় ঘুমাত। ছায়ার চৌকো ঘরগুলিতে তার বোন তেঁতুলের বিচি রেখে সংখ্যা শেখাল।|Baby Saju slept in the light cast by a bamboo blind. His sister used the squares of its shadow to teach him numbers with tamarind seeds.
এক মেলায় চিক খুলতে গিয়ে মাঝখান ছিঁড়ে গেল। সাজু বাজার গোটানোর পরে বসে সমান দুই ভাগে বাঁধা শিখল।|A market blind tore in the middle when he tried to unroll it. After the stalls closed, Saju stayed to learn to bind it in two equal panels.
হাটে সাজু নিজের ছাউনি পাশের দোকানের সঙ্গেও ভাগ করল। বর্ষা ফুরোলে দোকানিরা মেরামতের বাঁশ সমান ভাগে কিনল।|Saju shared his market shade with the next stall. At the end of the rains the traders split the cost of bamboo for repairs.
বিয়ের আসরে উন্মুক্ত রাস্তার দিকে চিক নামাতে বললেন তাঁর সঙ্গী। সাজু কপাটের বদলে পাশের লোক দেখার মতো ছোট ফাঁক রাখল।|His partner asked for a blind on the road side of their wedding shelter. Saju left a little opening so they could still see the neighbours.
সন্তান রঙিন তেঁতুল বিচি দিয়ে হিসাব শেখাল ছোট ভাইকে। সাজু দোকানের দাগগুলোও পরের সপ্তাহে সেই রঙে রাঙাল।|His child taught a little brother to count with coloured tamarind seeds. The following week Saju painted the stall's marks in the same colours.
চিক তুলতে গেলে হাত ব্যথা করে বলে সাজু বাঁশে নতুন পুলি বসান। পরের রবিবার শিশুরা ঘর গুনতে গুনতে সেটি নিজেরাই চালায়।|When lifting the blind began to hurt, Saju fitted a pulley to the bamboo pole. Next Sunday the children counted squares as they ran it themselves.

হাট:রিনা|Rina
রিনার প্রথম চুড়ি ছিল মায়ের গোছানো বাজারের বাক্স থেকে। সে মেঝেতে ভাঙা টুকরাগুলো সাজিয়ে তাদের ঝিকিমিকিতে দুপুর চিনত।|Rina's first bangle came from her mother's market box. She laid out the broken pieces on the floor and knew noon from their glitter.
চুড়ি বাছতে গিয়ে ছোট কবজির ক্রেতাকে দোকানি ফিরিয়ে দিল। রিনা সুতো দিয়ে তার মাপ নিয়ে পরের হাটে ঠিক মাপের চুড়ি দেখাল।|A shopkeeper turned away a buyer with small wrists. Rina took a measure with thread and found the right bangle by the following market.
হাটে নিজের হাতে আগে চুড়ি পরে দেখায় রিনা। ফেটে গেলে বিক্রির দামে ওঠে না, ছোট টুকরাগুলো তার আয়নার পাড়ে যায়।|Rina tries on a bangle before selling it. If it cracks, she leaves it off the bill and sets the pieces around a mirror frame.
বিয়ের সাজে সোনার বদলে দুইজনের মায়ের কাচের চুড়ি পরলেন। ফেরার দিন বাক্সে ঠিক কোনটি কার তা দুই হাতে গুনে ফেরত দিলেন।|For the wedding she wore glass bangles from both mothers instead of gold. On return day she sorted the loans back into their own boxes by hand.
শিশুর হাতে কাচ ভাঙা দেখে সে মাটি দিয়ে আরেক রকম চুড়ি গড়তে শিখল। বাঁকা হলেও শিশুটি নিজেই তার রং বেছে নিল।|After glass broke in a child's hands, Rina learned to shape a different kind of bangle from clay. It sat crooked and the child chose its colour.
চোখে ঝিলিক লাগে বলে সে এখন ছায়ায় বসে মাপ নেয়। আয়নার পাড়ে পুরনো কাচ দেখলে নতুন দোকানিরা তার প্রথম বিক্রির ভুলটা শুনতে পায়।|Glare bothers her now, so she measures wrists in the shade. New stallholders who notice the old glass around her mirror hear about her first mistake.

হাট:কাসেম|Kashem
কাসেম জন্মানোর দিন বাড়িতে চাকি পাতা ছিল। গড়ানো চাকির তাল শুনে সে হাঁটার আগে মেঝে ঠুকে একই তাল তুলত।|A hand mill stood in the house on the day Kashem was born. Before he could walk he tapped the mill's rhythm on the floor.
দুদিন ধরে ঘষে ঠিক করা প্রথম পাথরটি বাজারের মাঝখানে ভেঙে গেল। সে টুকরা থেকে ছোট মশলা পেষার পাথর বানিয়ে ক্ষতি মেটাল।|The first stone he spent two days shaping broke at the market. He worked the pieces into spice grinders and recovered the cost.
কাসেম ভারী চাকি বাড়িতে পৌঁছে দিতেন। ভাড়ার অঙ্ক আগে জানিয়ে পথে একটিবার বিশ্রামের মজুরিও সঙ্গীকে দিতেন।|Kashem carried heavy mills to customers' homes. He declared the delivery charge up front and paid his helper for the rest stop too.
বাড়িতে চাকি কোথায় বসবে তা সঙ্গীকে জিজ্ঞেস করে কাসেম দরজার পাশের আলো বেছে নিলেন। দুজনে মেঝেতে শব্দ কমাতে মাদুর বিছালেন।|Kashem asked his partner where the mill belonged and they chose the daylight near the door. Together they laid a mat to soften the noise.
কচি হাতে প্রথম শিল ধরতে দিলে কাসেম বড় মাপটা সরিয়ে দিলেন। ছোট শিলে পিষে শিশুই দুপুরের মসলার পরিমাণ ঠিক করল।|When a young hand reached for the grinding stone, Kashem gave them a smaller one. The child ground and measured the seasoning for lunch.
কান ভরসা করে কাসেম বুঝতে পারেন কোন চাকি শুকিয়ে গেছে। নতুন পাথরে প্রথম হাতুড়ির আগে শিক্ষানবিশকে পুরনোটির শব্দ শোনান।|Kashem can hear when a mill has gone dry. Before the novice strikes a new stone, he lets them hear the old one working.

হাট:সালমা|Salma
সালমা জন্মেছিল আম কুড়ানোর মাসে। শৈশবে ঝরে পড়া আমের আঁটি থেকে যে গাছ তুলেছিল, ফল ধরার আগে সে খাতা ভরে তার উচ্চতা লিখল।|Salma was born in the mango season. She sprouted a fallen stone and filled a notebook measuring the tree before it bore fruit.
আচার নিয়ে প্রথম হাটে গেলে ঢাকনা উল্টে তেল বেরিয়ে গেল। বিনা দামে চেখে দেখা বাটিতে ভালো অংশটুকু তুলে সেই দিনই বাড়ি ফিরল।|Oil leaked when the lid of her first pickle jar tipped at market. She handed out the good part in tasting bowls and went home that day.
পরের বছর সালমা ভাঁড় ফেরত দিলে দামে ছাড় দিলেন। যে কৃষকের টক আম কেউ নেয়নি, তার সঙ্গে পুরো গাছের দর ঠিক করলেন।|The next year Salma offered a discount for returned jars. She made a deal for a whole crop from the farmer whose sour mangoes no one else wanted.
বিয়ের ভোজে বেশি মিষ্টি আচারের অনুরোধ এল। সঙ্গীর কাছে শুকনো মরিচ এনে দিয়ে সালমা দুই স্বাদের ভাঁড় আলাদা রাখলেন।|The wedding guests wanted a sweeter pickle. Salma asked her partner to fetch dry chillies and kept two flavours in separate jars.
সন্তান ঢাকনার গায়ে আঁটি এঁকে আমের আচার চেনাল। পড়তে পারেন না যে ক্রেতা, পরের রবিবার তিনি ওই দাগ দেখে নিজেই ভাঁড় নিলেন।|Her child drew a mango stone on the lid to identify the pickle. Next Sunday a customer who didn't read picked the jar by that mark.
সালমা এখন টানা তলায় থাকা ভাঁড় আর তোলেন না। ছায়ার গাছটার ফল পড়লে বসে থেকেই তার শব্দ গুনে কাজের ছেলেমেয়েদের ডাকেন।|Salma no longer lifts jars off the cellar floor. She counts fallen mangoes by ear from her seat and calls the young picklers over.

হাট:ফরিদ|Farid
ফরিদের জন্মের শীতটায় খেজুরের রস কম ছিল। সে হাঁটতে শিখে খালি ভাঁড়ে হাঁক দিত, মা শব্দ শুনে রান্নাঘর থেকে উত্তর দিতেন।|Palm sap was scarce the winter Farid was born. Once he could walk, he called into empty pots and his mother answered from the kitchen.
গাছের প্রথম হাঁড়ি বাঁধতে ভুল গিঁট দিয়েছিল। নিচে রস পড়ে যাওয়ার পরে সে অন্য গাছ বাছার আগে পুরনো গিঁটটা শিখে নিল।|He tied the wrong knot on his first sap pot. After losing a night's sap he learned the old knot before trying another tree.
ভোরের হাঁড়ি বিক্রি করতে ফরিদ আগেই পাড়ার খাবারের ভাগ সরিয়ে রাখলেন। বেশি দর বলা লোককে তিনি পরের দিনের সময় দিলেন।|Farid set aside the neighbourhood's share before selling the dawn pot. To the buyer bidding extra he offered a pickup the following morning.
বিয়েতে পিঠা ভাজার রাত দুজনে জেগে কাটালেন। রস কম হলে অতিথিদের ভাগ ছোট করে পরিচারকদের জন্যও পিঠা রাখলেন।|The two stayed up frying wedding cakes. With sap short, they served smaller portions and saved some cakes for the helpers.
শিশু খালি ভাঁড়ে ডাক দিয়ে তার উত্তর শুনতে চাইল। ফরিদ গাছ দেখাতে নিয়ে গিয়ে বদলে ভোরের পাখির ডাক শোনালেন।|A child called into an empty pot and wanted to hear its answer. Farid took them to the trees and let the dawn birds answer instead.
গাছে ওঠা ছেড়ে তিনি হাঁড়ির গিঁট দেখেন। ভালো দড়ি আগে পৌঁছায় নতুন ছেলেটির কাছে, যে এখনও ভোরে বাজারের নাম ডাকতে লজ্জা পায়।|Farid checks pot knots since he stopped climbing. The soundest rope goes to the youngster still too shy to call out the market's name at dawn.

হাট:বীণা|Bina
পাড়ার শিশুরা যখন খেলত, বীণা মায়ের সেলাইয়ের বোতাম গুনত। একটি বোতাম সে রাখল হারানো জামার বদলে নিজের গোপন সিন্দুকে।|While the children played, Bina counted her mother's sewing buttons. She saved one from a lost shirt in a little private box.
মেলার জামায় বোতাম ভুল পাশে লাগিয়ে সে মুখ লুকাল। এক বয়স্ক দর্জি নিজে পরে দেখালে সে বুঝল কোন হাতে কার কষ্ট হয়।|She put the buttons on the wrong side of a fair shirt and hid her face. An elderly tailor tried it on and showed which hand struggled.
হাটে বীণা শুধু কাপড় কেনেন না, পুরনো জামা নিয়েও ফেরেন। যে কাজে কাপড় বাঁচে তার দর দোকানির সঙ্গে আগে ঠিক করে নেন।|Bina comes back from the haat with worn shirts as well as new cloth. She negotiates for pieces she can save before doing the work.
বিয়ের পরে দুইজনের পুরনো জামা দিয়ে একখানা কাঁথা বানালেন। গোপন সিন্দুকের বোতামটি দিয়ে ভাঁজ আটকালেন।|After the wedding they made a quilt from their old shirts. The button from her private box held the fold closed.
শিশু জামার সামনে পকেট চেয়েছিল হাতে কাঁকর নেওয়ার জন্য। পরে পকেটের ছেঁড়া জায়গায় সে নিজেই প্রথম সেলাই দিল।|Her child asked for a front pocket for pebbles. When it tore later, the child put in the first stitch.
বীণার চোখে সুতো ঢোকানো কঠিন হয়। পুরনো জামার বোতাম গুনে তিনি বাজার থেকে এখনও ঠিক সংখ্যাটিই কিনে আনেন।|Threading a needle grows difficult for Bina. She still counts the buttons on the worn shirt and buys the right number at market.

হাট:আলম|Alam
আলমের নাম রেখেছিলেন হাটের কাঠের খেলনা বিক্রেতা। শিশুটি তাঁর দোকানে বসে প্রথমে চাকার শব্দ, তারপর শব্দ থামলে মুখ চেনা শিখল।|The wooden toy seller at the market named Alam. Sitting by the stall, the boy recognised the wheel sounds before he learned to recognise faces.
প্রথম খেলনা নৌকা বানিয়ে সে মেলার ডোবায় ডুবিয়েছিল। খিলটাকে খানিক সরিয়ে সেই নৌকাটিই পরের শিশুর হাতে দিল।|He sank his first toy boat in a pool at the fair. Moving the brace a little, he handed the same boat to the next child.
হাটের দোকানে আলম একখানা পানির বাটি রাখলেন। দাম দেওয়ার আগে যে কেউ নৌকা ভাসিয়ে দেখতে পারত।|Alam set a bowl of water at his stall. Anyone could float a boat before paying for it.
বিয়ের পর বড় নৌকা বানানোর শখটা বললেন। সঙ্গী আগে ছোট দুটো নৌকা দিয়ে খেলার আসর বসাতে বললেন, আর তাঁরা সেখানেই নতুন নকশা দেখলেন।|After marrying he talked about making larger boats. His partner suggested a play session with two small ones first, and that was where they found a new design.
সন্তান নৌকার পাল রঙিন কাগজে বানাল। আলম দাম বাড়াতে গিয়ে শুনলেন শিশুটি পালটা বিনা দামে দিতে চায়, আর তাতেই রাজি হলেন।|His child made sails from coloured paper. Alam was about to raise the price when the child wanted to give the sails away, and he agreed.
হাত কাঁপার পর মাপে কাটা বন্ধ হলেও তিনি ডোবার পাশে বসেন। নতুন খেলনার প্রথম যাত্রায় পানিটুকু আজও তাঁর কাছ থেকেই আসে।|Shaky hands ended his carving days, yet he still sits by the pool. He provides the water for a new toy's first voyage.
""")
    private val residents = listOf("""
হাসান|Hasan
শীতে হাসান জন্মেছিল তাঁতের ঘরে। মাকু আটকালেই সে কান্না থামিয়ে তাকাত; বোন তাই খালি মাকু চালিয়ে তাকে ঘুম পাড়াত।|Hasan was born beside a loom in winter. A caught shuttle silenced his crying, so his sister rocked him to sleep by running an empty one.
নীল রং নদীতে ফেলতে দেখে সে ডোবায় সাদা সুতো ভিজিয়ে রাখল। দূষিত রং উঠে এলে বড়দের সামনে সুতোর গিঁট খুলে দেখাল।|He dipped white thread downstream of the dye shed. When it came up stained, he untied the knot before the elders.
রংঘরে পানির পাত্র আলাদা করতে টাকা লাগল। হাসান প্রথম বরাতের লাভ দিয়ে একটি পাত্র কিনল এবং পালা করে ব্যবহারের তালিকা ঝুলিয়ে দিল।|Separate dye vats cost money. Hasan spent the proceeds of his first order on one and hung up a roster to share it.
বিয়ের পরে ঘরের তাঁত ঘোরানো নিয়ে তর্ক হয়। সঙ্গীর সকালের আলো চাই বলে সে তাঁত জানালা থেকে সরিয়ে নেয়।|They argued over the loom after marrying. Hasan moved it away from the window when his partner needed the morning light.
মেয়েটি ছেঁড়া কাপড় থেকে পুতুল বানাল। হাসান ওই টুকরো পোড়ানো বন্ধ করে শিশুদের জন্য এক ঝুড়ি জমাতে শুরু করল।|His daughter turned a rag into a doll. Hasan stopped burning scraps and kept a basket for the children.
হাতের জোর কমলে হাসান রং শুকায় কি না ছুঁয়ে বলেন। তাঁর ছাত্ররা সেই পুরনো নীল সুতোটি জানালায় ঝুলিয়ে রাখে।|When his grip weakened Hasan checked dry dye by touch. His pupils hung the old blue thread by the window.

শারমিন|Sharmin
কাঁঠাল পাকার সময় শারমিনের জন্ম। সব ভাইবোন কোয়া নিলে সে আঁটি কুড়িয়ে মাটির ভাঁড়ে ভরত।|Sharmin was born in jackfruit season. While her siblings took the pods, she gathered seeds into a clay pot.
চারা ভেঙে দিত বলে ছাগল তাড়াত সে। মালিকের সঙ্গে কথা বলে গাছ ঘিরে বেড়া দিল, ছাগলের জন্য রাখল আলাদা ছায়া।|She chased goats for breaking seedlings. After speaking to their keeper she fenced the trees and left the goats another patch of shade.
বাগানের প্রথম বছরে সব আঁটি এক পাশে বসিয়ে জায়গা শেষ করল। পরের বর্ষায় চারা বিনিময়ের দিন রাখল যাতে পথের ধারে গাছ ছড়ায়।|She filled the whole orchard with one planting the first year. Next monsoon she held a seedling exchange to spread trees along the lanes.
দুজনের ভিটায় গাছ বসানোর আগে তারা দুপুরের ছায়া দেখে নিল। দাওয়ায় আলো থাকবে বলে চারাটি গেল গোয়ালের পাশে।|They watched the midday shadows before planting at their new home. The sapling went by the cowshed so the porch would keep its light.
শিশু প্রথম ফলটি বেচতে চাইলে শারমিন তাকে হাটে নিয়ে গেল। দরের অংশ দিয়ে দুজনে একটা কোদাল কিনল।|When the child wanted to sell the first fruit, Sharmin took them to market. Part of the price bought a hoe for them both.
শারমিন আর গাছে ওঠেন না। কাঁচা গন্ধ পেলেই নাতিদের জানান কোন ফল দুদিন পরে কাটবে।|Sharmin no longer climbs. From the scent she tells her grandchildren which fruit will be ready in two days.

ইমরান|Imran
পাট শুকানোর মাচার ছায়ায় ইমরান হাঁটা শিখল। হাওয়ায় পাতা উড়লে সে সেগুলো ইট দিয়ে চাপা দিত।|Imran learned to walk in the shade of a jute rack. When leaves blew, he held them down with bricks.
এক মৌসুমে আগেই আঁটি বেঁধে ভেতরটা পচিয়ে ফেলল। পরে প্রতিটি বাঁধনের নিচে আঙুল ঢুকিয়ে আর্দ্রতা দেখতে শিখল।|He tied a crop too early and let it rot inside. After that he checked for damp under every binding with a finger.
আড়তদার ভেজা পাটের পুরো দাম দিতে চাইল। ইমরান ফেরত পাওয়ার ঝামেলা এড়াতে দুই ধরনের ওজনের তালিকা দিল।|A wholesaler offered full price for wet jute. Imran supplied two sets of weights to avoid a quarrel over returns.
ব্যবসার দড়ি আর সংসারের দড়ি এক গাঁটে রাখায় বারবার খুঁজতে হতো। তারা দুই খুঁটিতে দুই রঙের বাঁধন দিল।|They kept work cord and household cord in one tangled heap. Two posts with different coloured ties ended the search.
ইমরানের ছেলে আঁটি গোনা জানত, কিন্তু গাঁট খুলতে পারত না। ক্রেতা আসার আগে সে ছেলেকে খুলে ফের বাঁধতে দিল।|His son could count bundles and couldn't untie them. Before the buyer came, Imran let him open and retie the lot.
এখন নড়বড়ে পায়ে মাচায় ওঠেন না তিনি। এক গোছা পাট কাছে এনে গন্ধ নিয়েই ইমরান জানিয়ে দেন কোথায় বাতাস কম।|He no longer climbs the rack on unsteady legs. From one bundle's smell he can tell where air still needs to get through.

তানিয়া|Tania
তানিয়ার প্রথম খেলনা ছিল শূন্য খাতার মলাট। ভাই অক্ষর পড়ত, সে প্রতিটি দাগের পাশে নদীর মাছ এঁকে রাখত।|Tania's first toy was an empty book cover. Her brother read letters while she drew a river fish beside each mark.
বৃষ্টিতে বই ভিজলে তানিয়া পাতা আলাদা করে উঠানে বিছাল। পড়শিরা পা দেওয়ার আগে সে বাঁশের বেড়া দিয়ে পাঠশালা বানাল।|Rain soaked her books and Tania spread the pages in the yard. Before neighbours stepped on them she fenced off a little school with bamboo.
পাঠশালায় প্রথম শীতের ক্লাসে অনেকে এল না। সকালে গরু ছাড়ার পর ক্লাস ধরলে বেঞ্চগুলো ভরে গেল।|Her first winter class was half empty. She moved its start past the morning cattle chores and the benches filled.
বিয়েতে পাওয়া পিঁড়িগুলো দুইজন মিলে পাঠশালায় দিল। বাড়িতে মাদুরে খেতে বসে তারা প্রথমদিনের শিশুর সংখ্যা গুনল।|They gave their wedding stools to the school. Eating on a mat at home, they counted the first day's pupils.
তানিয়ার শিশু ডান দিক থেকে নিজের নাম লিখল। সে কাগজটি রেখে দিল যাতে পরের বছরে নিজের উন্নতি দেখতে পারে।|Tania's child wrote their name from the wrong end. She saved the page so they could see their own progress the next year.
চোখে কম দেখলেও তানিয়া দাওয়ায় শুনে পড়া ঠিক করেন। বইয়ের গল্প অর্ধেক হলে তিনি ছাত্রদের মুখে শেষটা শুনতে চান।|Her sight faded, but Tania still checked reading aloud from the porch. When a story stopped halfway, she asked her pupils to invent the ending.

রফিক|Rafik
রফিক জন্মের মাসে গ্রামের একমাত্র মসজিদের চাল ফুটো ছিল। হাঁটা শিখেই ফোঁটা পড়ার নিচে বাটি সরানোর ভার নিল সে।|The mosque roof leaked the month Rafik was born. As soon as he could walk, he was put in charge of moving the bowls beneath the drips.
হামানদিস্তা দিয়ে চুন ভাঙতে গিয়ে সে হাত ব্যথা করল। রাজমিস্ত্রির কাছে গিয়ে শিখল কোন টুকরো আগে ভেজাতে হয়।|Pounding lime hurt his arm. A mason taught him which pieces needed soaking first.
প্রথম চাল তুলে সে বুঝল বাতাসের দিক ভুল ধরা হয়েছে। মজুরি খরচ হয়ে গেলেও রফিক বাঁশ খুলে ঢাল ফের বসাল।|On his first roof he got the wind direction wrong. With his wages already spent, Rafik reopened the bamboo frame and reset the slope.
বিয়ের ঘরে নতুন চাল দেওয়ার আগে সে তিন দিন বৃষ্টির অপেক্ষা করল। সঙ্গী পুরনো ফুটোগুলো চক দিয়ে এঁকে দিলেন।|Before reroofing their new home, he waited three days for rain. His partner chalked each of the old leaks.
শিশুকে বাটি দিতে গিয়ে রফিক প্রথমে ছোটটাই বাড়িয়ে দিল। অনেক ফোঁটা পড়ছে দেখে শিশু বড় হাঁড়ি আনল; রফিক তার কথা মেনে নিল।|Rafik first handed his child the smallest bowl. Seeing the steady drip, the child fetched a pot instead, and Rafik yielded.
এখন চাল বেয়ে ওঠে শিক্ষানবিশেরা। রফিক নিচে বসে বাটির আওয়াজ শুনেই বলে দেন কোন কোণা দেখতে হবে।|Apprentices climb the roofs now. Rafik listens to the bowls from below and tells them which corner needs checking.

মর্জিনা|Morjina
ধানের গোলা ভরার সন্ধ্যায় মর্জিনার জন্ম। ছোটবেলায় সে মাপ পাত্রের ফুটো হাত দিয়ে চেপে চাল বাঁচাত।|Morjina was born on a granary evening. As a child she pressed a finger into the measuring cup's hole to save the grain.
বন্ধু ধার নিতে এসে নাম লিখতে লজ্জা পেল। মর্জিনা রঙিন গুটি দিল, আর খাতায় শুধু গুটির চিহ্ন রাখল।|A friend was ashamed to sign for a loan of rice. Morjina gave them a coloured counter and marked only that token in the book.
খরার বছর নতুন ধার বন্ধ করার কথা উঠল। মর্জিনা সব ঋণ একদিনে না খুলে ছোট কিস্তিতে গোলার দরজা খুলতে রাজি করাল।|In a drought the village considered stopping loans. Morjina persuaded them to open the store for smaller instalments.
বিয়ে করে প্রথম মাসেই ঘরের হাঁড়ি আর সমিতির হাঁড়ি গুলিয়ে গেল। দুজন কাদা দিয়ে ঢাকনায় নিজেদের আলাদা চিহ্ন গড়লেন।|In their first month together the household and the co-op pots got mixed up. They pressed separate clay marks into the lids.
সন্তান গুটির রং গুলিয়ে ফেলায় মর্জিনা কেবল রং রাখা বন্ধ করল। গোল আর চৌকো গুটিও যোগ হলো।|When her child confused two colours, Morjina stopped relying on colour alone and added round and square counters.
চোখ বন্ধ করেও গুটি চিনতে পারেন বলে শেষ দিকের হিসাব তিনি শুনে যাচাই করেন। নতুন লেখককে মাপের পাত্রে ফুটো দেখতে বলেন।|She can identify the counters by touch and checks the later accounts by ear. New clerks are always asked to look for holes in the cup.

কামাল|Kamal
নতুন বাঁশের বাঁশি শুনে শিশু কামাল প্রথম হাসল। বড় ভাই সেই ফাটা বাঁশি আর আগুনে দেননি।|Baby Kamal first smiled at a bamboo flute. His brother never threw the cracked instrument into the fire.
পড়ার পথে সে তিন পাখির ডাক তুলে বাজাল। একটা না মিললে অপেক্ষা করে আবার শুনতে শিখল।|On the way to school he imitated three birds. When one call didn't match he learned to wait and listen again.
হাটে নতুন বাঁশির আওয়াজ চায়ের দোকানের পাশের ছেলেটির কানে লাগল। কামাল পরীক্ষা করার জন্য দূরের তালগাছ বেছে নিল।|His new flutes were too loud for a boy at the tea stall. Kamal moved his testing to a distant palm tree.
বিয়ের গানে পুরনো সুর ভুলে গেলে সঙ্গী অর্ধেক গেয়ে ধরলেন। পরের বার কামাল তাঁর কণ্ঠের উপযোগী সরু বাঁশ কাটল।|When he lost an old tune at their wedding, his partner sang half of it. Next time he cut a thinner flute for that voice.
শিশুর বাঁশিতে শুধু বাতাস বের হলো। কামাল নিজের আঙুল সরিয়ে ওকে ছিদ্রের কিনারাটা খুঁজতে সময় দিল।|Only air came out of the child's flute. Kamal took his fingers away and let the child find the rim of the hole.
শ্বাস ছোট হলে কামাল বাঁশি বানিয়ে অন্যকে বাজাতে বলেন। যে ফাটা বাঁশিতে প্রথম হেসেছিলেন, তা এখনও আগুনে দেননি।|Short of breath, Kamal now makes instruments for others to play. The cracked flute that made him laugh has never gone into the fire.

সুমি|Sumi
কুয়াশার ভোরে সুমির দাদি তাকে গরম শালের মধ্যে নিলেন। বড় হয়ে সেই শালের রং দেখে সে মায়ের গল্প জানতে চাইল।|Her grandmother wrapped newborn Sumi in a warm shawl one foggy morning. Its colours later made her ask about her mother.
প্রথম নকশায় ছায়া ভুল দিকে পড়েছিল। সুমি এক বিকেল হাঁসের পাশে বসে আলো কোথায় সরে তা দেখে নতুন রেখা কাটল।|The shadow in her first pattern fell the wrong way. Sumi sat by the ducks one afternoon and traced the moving light afresh.
মেলায় দাম না ওঠায় সুমি একটি লেপ ভেঙে কাজের সময়ের হিসাব দিল। পরের বরাতে মজুরি ভাগ আগে ঠিক হলো।|When a quilt fetched too little at the fair, Sumi laid out how long its pieces took. The next order began with a wage agreement.
নিজেদের লেপে তার সঙ্গী পুরনো জামা দিলেন। ফাটা অংশ ঢাকার আগে সে বলল, এই দাগ কোন দিনের? দুজনে দাগটি ওপরেই রাখল।|Her partner gave an old shirt for their quilt. Before hiding a tear she asked where it came from. They kept the mark on top.
সন্তান বেঁকে সেলাই করায় সুমি খুলে ফেলেনি। ওই রেখার পাশ ধরে শিশুই পরে পাখির নকশা করল।|Sumi left the crooked stitches her child made. The child later followed the line to embroider a bird.
সূঁচে সুতো পরান এখন ছাত্রীরা। সুমি শালের পাশে হাত রেখে প্রতিটি রং কোন শীতের তা বলে দেন।|Pupils thread the needles now. With her hand on the shawl, Sumi tells which winter each colour came from.

নাজমুল|Nazmul
জন্মের পর নাজমুলের নাম লিখে চিঠি গেল ওপারের ঘরে। ছোটবেলায় সে প্রতি শুক্রবার ফেরত চিঠির খাম গুনত।|A letter carried Nazmul's name to the far bank after he was born. Every Friday as a child he counted the replies.
হাটের ঠিকানা ভুল পড়ে একবার নদীর ভুল পাড়ে গেল। তারপর থেকে একই নামের গ্রামে আলাদা গাছের ছবি এঁকে রাখল।|He once read a market address wrong and reached the opposite shore. He drew a different tree by each village with the same name.
ডাকের ব্যাগ ভিজে গেলে নাজমুল ঠিকানা মুছে যাওয়া চিঠি খুলে পড়তে অস্বীকার করল। পরিচিতির সূত্র জানতে সে ফেরত ঘাটে গেল।|When the mailbag soaked through, Nazmul refused to open letters with blurred addresses. He returned to the landing for clues to the senders.
বিয়ে করে দুই গ্রামে সমান দিনে যাওয়া গেল না। দুজনে মাসের প্রথম সপ্তাহ বাড়ির চিঠির জন্য ফাঁকা রাখলেন।|Marriage made it impossible to visit both villages equally. They reserved the first week of each month for family letters.
সন্তান তার নামে একটা খালি খাম লিখেছিল। নাজমুল খাম ফেরত দিয়ে প্রথমবার উত্তর লেখার জন্য নিজের সঙ্গে কলম দিল।|His child addressed an empty envelope to him. He returned the envelope and lent his own pen for a first reply.
দূরের পথ কষ্ট হলে নতুন ডাকবাহককে সে গাছের আঁকা মানচিত্র দিল। হারানো গাছগুলোর পাশে তারা নতুন দাগ আঁকল।|When the long routes grew hard, he handed the map of trees to a new carrier. They drew fresh landmarks beside the vanished ones.

হালিমা|Halima
জন্মের খবর শুনে হালিমার খালা চিড়া ভিজিয়েছিলেন। হাঁটা শেখার পরে সে ভেজা চিড়ার পানি হাঁসের পাত্রে নিয়ে যেত।|Halima's aunt soaked flattened rice at news of her birth. Once she could walk, Halima took the soaking water to the ducks.
এক বৃষ্টিতে উঠানে উনুন নিভে গেল। হালিমা বাতাস চলার ফাঁক রেখে চালাঘরে ছোট উনুন বসাতে শিখল।|Rain put out the stove in the yard. Halima learned to set one in a shed with openings for the air.
হাটে ভাজা চিড়ার দাম বাড়াতে বলা হয়। হালিমা ছোট ঠোঙার দাম রেখে বড় ঠোঙা আলাদা করল যাতে খুদে ক্রেতারাও আসে।|Asked to raise the price of toasted rice, Halima kept a small packet at the old price and offered a larger one beside it.
বিয়ের বাড়িতে মেহমান বাড়ায় চাল ফুরিয়ে আসছিল। সে আর তার সঙ্গী হাঁড়ির খবর জানিয়ে সবাইকে একবার মেপে দিলেন।|When extra wedding guests stretched the rice, she and her partner told everyone what was left and measured one helping each.
ঝাল খেতে না পারা শিশুটির জন্য আলাদা কৌটা রাখতে গিয়ে হালিমা দেখল হাটের আরও অনেকের সেটি দরকার।|She put aside a mild tin for her child and discovered many people at the market wanted it too.
দোকানের কাজ কমিয়ে হালিমা এখন কেবল প্রথম কড়াই দেখেন। কখন আঁচ নামবে, সে সময়টা তিনি গন্ধে মাপেন।|Halima runs only the first pan now. By its smell she knows when to lower the flame.

আকবর|Akbar
আকবরের দোলনা ছিল খেজুরপাতার, দড়ির এক মাথা সে মাথার কাছে টানত। দাদা বাঁধন মজবুত করে তাকে গিঁট দেখালেন।|Akbar's cradle was made of palm leaves. When he tugged one end, his grandfather retied it and showed him the knot.
গাছের হাঁড়ি নামাতে গিয়ে প্রথম দড়ি পুড়ে ছিঁড়ল। আকবর ছায়ায় নতুন দড়ি রেখে রোদে ঝোলানো পুরনোটা পরীক্ষা করল।|His rope snapped while lowering a palm pot. Akbar stored the new one in shade and examined the sun-exposed old fibre.
রসের হাঁড়িতে পিঁপড়া দেখে সে হাঁড়ি বদলানোর খরচ হিসাব করল। শেষে মজবুত ঢাকনা কিনে খালি পাত্রের ওপর প্রথমে পরীক্ষা চালাল।|Ants got into the sap and he priced replacement pots. He bought sound lids instead and tried them on empty vessels first.
বিয়ের সকালে রস নামাতে যাবে কি না নিয়ে ঝামেলা হলো। দুজন মিলে সেদিনের জন্য পাশের গাছিকে হাঁড়ি ভাগ করে দিলেন।|They disagreed about tapping palms on the wedding morning. Together they gave that day's pots to a neighbouring tapper.
শিশু গাছের গায়ে পা রাখতে চাইল। আকবর মাটিতে পড়ে থাকা গুঁড়িতে আগে নামার কৌশল শেখাল।|His child wanted a foothold on a trunk. Akbar taught them how to get down first, on a log close to the earth.
গাছে ওঠার কাজ ছাড়লেও তিনি দড়ির ছেঁড়া তন্তু বের করেন। নতুন গাছিরা মেয়াদ পার হওয়ার অপেক্ষা না করে তাঁর কাছে দড়ি আনে।|He gave up climbing but still spots frayed fibres. Young tappers bring him ropes before the scheduled replacement date.

রেহানা|Rehana
মাটির পুতুলের বাক্স যেখানে রাখা ছিল, সেই ঘরে রেহানা জন্মাল। মুখ আঁকার বয়সে সে সব পুতুলের ভুরু আলাদা করত।|Rehana was born in the room where the clay dolls were stored. When she could paint faces, she gave every doll different eyebrows.
একটা পুতুল মাঝখানে ভেঙে গেলে সে নতুন মাটি দিয়ে জোড়া লাগাল। পুরনো ভাঙা রেখা ঢাকেনি।|One doll broke down the middle and she joined it with new clay. She left the old crack visible.
হাটের দোকানে শুধু হাসিমুখ নিতে চাইলে রেহানা রাগী পুতুল কারও অন্যায় আটকানো দেখিয়ে সাজাল। সেদিন ওটাই প্রথম বিক্রি হলো।|The shop wanted smiling dolls only. Rehana arranged an angry doll stopping an injustice, and it sold first.
বিয়ের পাত্র সাজাতে গিয়ে সঙ্গীর বাড়ির নকশা শিখলেন। তাদের চুলায় দুটো ভিন্ন ঢাকনার জন্য জায়গা হলো।|Decorating their wedding pottery, she learned her partner's family pattern. Their stove made room for two distinct lids.
শিশুর হাতের ছাপ রেখে রেহানা মাটিটা পোড়ালেন। ছাপ না ঘষে কাপের হাতল সেদিকেই ঘুরিয়ে দিলেন।|Rehana fired a child's handprint in clay. Instead of smoothing it, she turned the cup handle towards the print.
রং মেশাতে চোখের বদলে আঙুল ব্যবহার করেন তিনি। ছাপ পড়া কাপটি তাকেই দেন যে ভাঙা পুতুল জুড়তে শিখেছে।|She mixes paint by feel now and offers the printed cup to an apprentice who has learned to mend a broken doll.

শাহীন|Shahin
শাহীনের জন্মের রাতে চালার ওপরের দিক থেকে হুতুম ডাকছিল। ছোটবেলায় সে ডাকের আগে একবার, পরে দুবার চোখ মেলত।|A spotted owlet called from above the roof the night Shahin was born. As a child he opened his eyes once before the call and twice after it.
বন্ধুদের সঙ্গে রাতের মাঠে গিয়ে ঘাসের বাসা দেখতে পেল। কারও লণ্ঠন কাছে না আনতে বলে সে দিনের আলো পর্যন্ত অপেক্ষা করল।|He found a nest in the grass on a night walk. He asked the others to keep their lamps away and waited for daylight.
পাখি ফসল খেতে এলে শাহীন সব মাঠ জাল দিয়ে ঢাকতে রাজি হলো না। একটি আইলে ছোট দানা রেখে ক্ষতি দিন ধরে মাপল।|When birds came for the crop, Shahin tried leaving grain on one bund and tracking losses by day before netting the whole field.
সংসারে ভোরের ডাক শুনতে উঠে সঙ্গীর ঘুম ভাঙাত সে। দরজায় কাপড় জড়িয়ে দুজন দরজার কড়া চুপ করল।|Getting up before dawn kept waking his partner. They wrapped cloth around the latch to quiet the door.
সন্তান ডানার সংখ্যা এঁকে জানতে চাইল সব ছায়া কি একই পাখির। শাহীন তাকে মাঠে নিয়ে দুই দিকে দাঁড় করাল।|His child drew wings and asked if every shadow was the same bird. Shahin took them into the field to look from two sides.
হাঁটুতে ব্যথা হলে শাহীন উঠানে অপেক্ষা করেন। ছোটরা পাখির দেখা লিখে আনলে সময়ের পাশে আকাশের অবস্থাও লিখতে বলেন।|With sore knees Shahin waits in the yard. When children bring sightings, he asks them to record the sky beside the hour.

পারভীন|Parvin
পারভীনের জন্মের দিন জোড়া কলসির একটি ফেটে গেল। সেই কলসির খোল সে পরে তুলসির টব করেছিল।|One of a pair of pitchers cracked on the day Parvin was born. Later she turned it into a planter for holy basil.
পানির লাইনে এক বৃদ্ধার কলসি টেনে দিল সে। তারপর বয়সের বদলে সেদিন কার হাত খালি, তা দেখে কাজ ভাগ করল।|She carried a pitcher for an older woman in the water line. After that she assigned help by who had a hand free that day.
নলকূপ নষ্ট হলে মিস্ত্রির অপেক্ষা দীর্ঘ হলো। পারভীন পাড়ায় ঘুরে নষ্ট হাতলের মাপ লিখে প্রথম অতিরিক্ত যন্ত্রাংশ জোগাড় করল।|The pump broke and the wait for a mechanic dragged on. Parvin took measurements door to door and found the first spare handle.
বিয়ের পরে অন্য পাড়ায় এসে তার জল তোলার পালা বদলাল। দুজন মিলে সকালে আর বিকেলে একবার করে ভাগ করে নিল।|Marriage took her to another lane and a different water shift. They split the work, one morning trip and one evening trip.
শিশু এক কলসি তুলতে না পারায় পারভীন দুটো ছোট পাত্র দিল। খেলতে যাওয়ার পথেই সে অর্ধেক জল নিয়ে ফিরতে পারল।|When the child couldn't lift a pitcher, Parvin offered two little pots. Half the water could come home on the way back from play.
পাড়ার শিশুরা এখন কলসি তোলে। পারভীন দাওয়া থেকে হাতলের আওয়াজ শুনে বোঝেন নতুন পিন কখন লাগবে।|The neighbourhood children carry the water now. From the porch Parvin hears when the handle is going to need a new pin.

মোস্তফা|Mostafa
মোস্তফার জন্মের পর শস্য শুকাতে বারান্দা ফাঁকা করা হয়। সে হামাগুড়ি দিয়ে এসে ধানের ওপর নিজের হাতের রেখা ফেলে যেত।|The porch was cleared for drying grain after Mostafa was born. He crawled out and left little tracks across the rice.
ঘুড়ি উড়িয়ে সে বাতাসের দিক বুঝতে শিখল। তারপর বীজ শুকানোর চাটাই কোন মুখে দিতে হবে, প্রথমবার পুরনোদের জানাল।|Kites taught him to read the wind. Soon he was advising the elders which way to turn the seed mats.
চাতাল ভাড়া নিয়ে প্রথম বৃষ্টিতে শস্য ভিজে গেল। মোস্তফা রোদ দেখে সময় দেওয়ার বদলে তারিখ বদলের নিয়ম লিখে দিল।|Rain soaked his first rented drying yard. Mostafa wrote a rescheduling rule instead of promising sunshine.
বাড়ির জায়গা ভাগ করতে সঙ্গী মেশিনের শব্দ শুনতে বললেন। চালার দিক পাল্টালে রান্নাঘর থেকে আবার কথা শোনা গেল।|His partner asked him to listen to the machine before dividing their land. Turning the shed made kitchen conversation possible again.
শিশু আঙুল দিয়ে দানা আঁকছিল। মোস্তফা রোদে থাকা চালের বদলে শুকনো বালু দিয়ে তার জন্য আলাদা চাটাই পাতল।|The child was tracing paths in the grain. Mostafa spread another mat with dry sand for them to draw in.
এখন দানা দাঁতে না কেটেও মোস্তফা শুকনো শব্দ চেনেন। ঘুড়ির সুতো যার হাতে, সে-ই চাতালের প্রথম পালা ঠিক করে।|He recognizes dry grain by sound now. Whoever holds the kite string gets to choose the first drying shift.

আয়েশা|Ayesha
আয়েশার জন্মের সময় দাইয়ের জুতো কাদায় আটকে গেল। বড় হয়ে সে বৃষ্টির দিনে দরজার কাছে ইট সাজাত।|The midwife's sandal stuck in mud when Ayesha was born. Growing up, Ayesha lined the thresholds with bricks on rainy days.
খেলার সময় ছোটদের একজন নামতে পারল না। আয়েশা ইট বসানোর দূরত্ব নিজের পা বাদ দিয়ে তার পায়ে মাপল।|A smaller child couldn't step down during a game. Ayesha adjusted the bricks to that child's stride.
বাঁশের সাঁকোয় কারও ভর দেওয়ার জায়গা ছিল না। সে দুই বাড়ি থেকে বাঁশ চেয়ে তিন উচ্চতায় ধরে হাঁটার রেল দিল।|The footbridge gave people nothing to hold. She borrowed bamboo from two homes and added rails at three heights.
সংসারের উঠান উঁচু করতে গিয়ে পানি পড়শির দিকে যেতে লাগল। দুজনে এক বিকেলে নালা কেটে পুকুরের দিকে ঘোরালেন।|Raising their yard sent water into the neighbour's. They spent an afternoon cutting a drain towards the pond.
শিশু সাঁকোর রেল বেয়ে খেললে আয়েশা বকা দিয়েই থামেনি। পাশের খোলা জায়গায় নিচু কাঠের দোল বসাল।|When her child climbed the rail, Ayesha put a low wooden swing in the clearing nearby.
যে সাঁকোতে এখন তাকে ধরতে হয়, সেখানে দাঁড়িয়ে তিনি বলেন শেষ ধাপটা একটু বড়। নতুন কারিগর নিচে নামিয়ে দেখে নেন।|She needs a rail herself now and notices that the last step is too deep. A new carpenter comes down to check it.
""", """
হারুন|Harun
হারুনের জন্মের ভোরে কাঁসার বাটিতে আলো পড়ে ঘর ভরে গিয়েছিল। শিশুটি শব্দের আগে ওই ঝিলিকের দিকে ফিরত।|Morning light filled the birth room from a brass bowl. As a baby Harun turned to its glint before its sound.
মেলায় থালা বাজিয়ে ডাকতে গিয়ে সে একবার পণ্য ফেলে দিল। তারপর বসে বসে দূরের ক্রেতাকে ডাক পৌঁছানোর পথ বের করল।|Calling customers at the fair with a plate, he dropped his wares. He found a way to send sound across the stalls while seated.
হাটের ঝগড়ায় দুই বিক্রেতার ওজন আলাদা বেরোল। হারুন নিজের বাটি সরিয়ে খালি পাল্লা দিয়ে শুরু করতে বলল।|Two sellers disagreed at the scales. Harun took his own bowl away and suggested they start with empty pans.
বিয়েতে সে ভারী থালা আনল, সঙ্গী সেগুলো বহন করতে পারবেন কি না জিজ্ঞেস করলেন। তাদের প্রতিদিনের ব্যবহার হলো পুরনো হালকা বাটি।|He brought heavy serving plates to the wedding. His partner asked who would carry them. They kept the old light bowls for daily meals.
শিশু থালা নিয়ে শব্দ করলে হারুন পথের গরুগুলো চমকে উঠতে দেখল। ঘরের মধ্যে শব্দের সময় বেঁধে দিল, দাওয়ায় দিল নরম কাঠ।|The child rattled a plate and startled cattle in the lane. Harun set noisy hours indoors and offered soft wood on the porch.
হাত নড়লে এখন থালায় আলোর দাগও নড়ে। নতুন বিক্রেতাকে হারুন প্রথমে পাল্লা সাম্য করতে শেখান।|His hands move and so does the light on the plate. Harun begins with empty scales when teaching new sellers.

বিলকিস|Bilkis
নৌকায় ওঠার সিঁড়ির পাশের ঘরে বিলকিসের জন্ম। খেলা করতে করতে সে পায়ের শব্দ শুনে পরিচিতদের নাম বলত।|Bilkis was born beside the boat steps. Playing there, she learned to recognize people by their footsteps.
এক অপরিচিত লোকের ঝুড়ি নামাতে গিয়ে নাম জিজ্ঞেস করল। সে দিন থেকে পথের খবর সংগ্রহের পাশে কার কাছ থেকে শুনেছে তাও লিখল।|Helping a stranger with a basket, she asked his name. From then on she recorded the source beside each piece of news.
হাটে চালের অভাবের গুজব ছড়ালে বিলকিস তিন দোকানে গিয়ে ভাঁড়ার দেখল। ফিরতি পথে ঠিক কোন দোকানে চাল আছে তা জানাল।|When a rice shortage rumour spread, Bilkis checked three stores. On the way back she told people exactly which ones still had rice.
বিয়ের খবর ঘোষণার আগে বাড়ির দূরের আত্মীয়দের নৌকা চলবে কি না জেনে নিল। দুজন মিলে নিমন্ত্রণ দুই দিনের করল।|Before announcing the wedding she checked whether distant relatives' boats would run. They spread invitations over two days.
সন্তান প্রথম খবর আনল যে সাঁকো ভেঙেছে। বিলকিস নিজে গিয়ে দেখে ফিরল, শুধু শেষ পাটাতন সরে গেছে। দুজনে আবার খবরটা বলল।|Her child reported a broken bridge. Bilkis checked and found that just the end plank had shifted. They gave the corrected account together.
সিঁড়ি বেয়ে আর নামেন না তিনি। হাটের খবর শুনলে আগে বলেন ভাঁড়ারের কাছে কে গিয়েছিল, তারপর গল্প শোনেন।|She no longer takes the stairs. When market news reaches her, she asks who saw the store before listening to the story.

সিরাজ|Siraj
মাঠের আলের কাছে সিরাজের জন্মশয্যা ছিল। রাতে শেয়াল ডাকলে বাবা দরজার বাইরে খালি কৌটা ঝুলিয়ে রাখতেন।|Siraj was born in a room by the fields. When jackals called at night his father hung an empty tin outside.
গরু চরার সময় ছায়া কোথায় পৌঁছয় দেখে সে ফেরার সময় ধরল। মেঘলা দিনে সেই হিসাব ভেঙে যাওয়ায় সঙ্গীদের ঘণ্টা বাঁধতে বলল।|He timed the cattle's return by the edge of the shade. On cloudy days he asked the other herders to use a bell.
পাড়ায় রাতের পাহারা দিতে গিয়ে সিরাজ এক আলো দেখে সবাইকে ডাকল। পরে বুঝল আলো ছিল ধানের চাতালে। এরপর বিপদের সংকেত আলাদা করল।|On watch he called everyone out over a light that turned out to be the drying yard. He arranged a separate alarm signal after that.
বিয়ের পর রাতে ফিরতে শব্দ হলে পাশের শিশুটি ঘুমাতে পারত না। দুজনে সিঁড়িতে পাটি বিছিয়ে পায়ের শব্দ কমাল।|After the wedding his late steps woke a child next door. Together they put matting on the stairs.
সন্তান মাঠ ছেড়ে বাড়ি ফিরতে ভুললে সিরাজ ঘণ্টা নিয়ে পথে দাঁড়াল। দুজনে পরের সন্ধ্যার সময় বদলে নিল।|On the evening his child forgot to come home, Siraj waited in the lane with the bell. They agreed to come back earlier the next day.
এখন সিরাজ পাহারা ভাগের খাতা দেখেন। যে রাতে তরুণ পাহারাদারের পরীক্ষা আছে, সেই পালা বদলে দেন।|Siraj keeps the night watch roster now. He changes the shift whenever a young watchkeeper has an exam.

মনোয়ারা|Monowara
মনোয়ারার জন্মের রাতে চালের তলায় শালিক ঢুকেছিল। সকাল হলে ছোট ভাই দরজার ঝুল তুলে তাকে ছেড়ে দিল।|A mynah got under the roof the night Monowara was born. In the morning her little brother lifted the curtain and released it.
রোদে শুকনো আমের আচার গুনতে গিয়ে সে একটি টুকরো হারাল। ইঁদুর ভেবে ঝুড়ি ঢাকতে গিয়ে ছোট বোনের মুখে আম দেখে হাসল।|Counting mango pickle pieces in the sun, she found one missing. She went to cover the basket against mice and saw her sister chewing.
পুরো পাড়ার আম একসঙ্গে এলে মনোয়ারা ঝুড়িতে পাতার চিহ্ন রাখল। কার টক কার মিষ্টি, ভালো করে দেখে ঢাকনা লাগাল।|When the lane brought in mangoes all at once, Monowara marked baskets with leaves and checked sour and sweet before closing each lid.
সঙ্গীর মায়ের আচার খুব ঝাল ছিল। বিয়ের পর তারা দুই হাঁড়ির স্বাদ পাশাপাশি রেখে নতুন মিশ্রণ বানাল।|Her partner's mother pickled with strong chilli. The pair tasted from both pots and made a blend together.
শিশুটি পাত্র খোলার দিন গুনতে গিয়ে মাঝখানে ভুলে গেল। মনোয়ারা ঢাকনায় কাঠি বাঁধল, প্রতিদিন একটি খুলে রাখতে দিল।|Her child lost count waiting to open a jar. Monowara tied sticks to the lid and let them remove one each day.
এখন দাঁতে টক কম সহ্য হয় বলে তিনি আচার মুখে দেন সামান্য। নতুন স্বাদ বেছে দেওয়ার আগে নাতনির মত শোনেন।|She tastes only a little pickle now that her teeth mind the sourness. She asks her granddaughter before settling on a new flavour.

আরিফ|Arif
জন্মের দিন ঘরে ঢোল বাজছিল। আরিফ পরে খালি হাঁড়িতে সেই তাল খুঁজত।|A drum was sounding when Arif was born. Later he looked for its beat on empty pots.
জলসায় ঢোলের চামড়া ফেটে গেলে সে ঢাকনা বাজিয়ে দলকে থামতে দিল না।|When a drumhead broke at the fair, he kept the troupe going on a pot lid.
শাদির বায়না একদিনেই দুটো এলে আরিফ একটিতে নিজের ছাত্রদল পাঠাল, পুরো মজুরিও দিল।|With two wedding bookings on one day, he sent his pupils to one and paid them the full fee.
নিজের বিয়েতে সঙ্গী জানালেন তিনি জোরে বাজনা সহ্য করেন না। আরিফ উঠানে শুধু মৃদু তাল রাখল।|His partner couldn't bear loud drumming, so Arif kept a gentle beat in the yard at their wedding.
শিশু তালের সঙ্গে হাত না মেলালে সে হাত বাড়িয়ে তার ছন্দটিই ধরল।|When the child clapped off beat, Arif listened and picked up the child's rhythm instead.
কানে কম শোনেন বলে মেঝেতে হাত রেখে এখন ঢোলের ওঠানামা বোঝেন। পুরনো ঢাকনাটি পাশে থাকে।|With his hearing fading, he feels the beat through the floor. The old lid stays beside him.

নুসরাত|Nusrat
পুকুরপাড়ের নরম মাটিতে নুসরাতের প্রথম পায়ের ছাপ পড়ে। দাদি সেটি শুকিয়ে ঘরে রেখেছিলেন।|Nusrat's first tracks sank into the pond bank. Her grandmother dried one and kept it indoors.
পায়ের ছাপ দেখে বক আর হাঁস আলাদা করতে শিখে সে পুকুরের ধার পরিষ্কার রাখার দল বানাল।|After learning to tell heron tracks from duck tracks, she started a crew to clear the pond bank.
কুমোরের কাজে সে হাঁড়ির তলা চ্যাপ্টা রাখল যাতে কাদার ওপরও পাত্র স্থির থাকে।|As a potter she made her jars flat-bottomed so that even on mud they stood firm.
বিয়ের পাত্রে দুই জোড়া পায়ের ছাপ বসাতে গিয়ে সঙ্গীর জুতোর বাঁকা রেখা রেখে দিল।|She pressed two sets of tracks into a wedding pot and kept the crooked line of her partner's shoe.
বাচ্চা কাদা ছুড়ছিল। সে উল্টে পড়া মাটির মুঠোটা তুলে দুজনে একটা বকের মূর্তি গড়ল।|When her child threw mud, she retrieved a clod and together they shaped it into a heron.
নুসরাত এখন চাকার পাশে বসে ছাপ চিনিয়ে দেন। নিজের প্রথম পায়ের ছাপটা তিনি আবার পুকুরের ধারে রাখেন।|Nusrat identifies the prints beside the wheel now. She returns her first footprint to the pond bank.

তানভীর|Tanvir
তানভীরের দোলনার ওপর দিয়ে ছেঁড়া ঘুড়ি উড়ে গিয়েছিল। সে পরে সেই ঘুড়ির কঞ্চি দিয়ে নৌকা বানাল।|A torn kite passed above Tanvir's cradle. He later made a boat from its spars.
পালের নৌকা ডুবলে সে কাগজে দাগ দিল ঠিক কোন দিকে হাওয়া ছিল। পরের বার পালের মুখ ঘুরল।|When his sailboat sank, he drew the wind direction on paper and turned the sail for the next run.
ঘাটে পালের কাপড় মেরামত করতে সে মজুরির সঙ্গে পরীক্ষার জন্য আধঘণ্টা চাইল।|When repairing sails at the landing, he asked for half an hour to test each one as part of the job.
সঙ্গী নদীর কাজ জানতেন না। দুজনে উঠানে কাপড় বেঁধে ঝোড়ো দিনের টান দেখলেন।|His partner had never worked on the river. They tied a sail in the yard to watch it strain on a windy day.
টান ধরতেই সন্তান সুতো ছেড়ে দিল। তানভীর তার সঙ্গে দূরে গিয়ে কাপড়টি কুড়িয়ে আনল।|As soon as a line jerked, the child let go. Tanvir went along to retrieve the cloth.
এখন নৌকা গুনে হাওয়া মাপেন তিনি। ছেঁড়া পাল আর ফেলেন না, নতুন মাঝিরা সেলাই শিখতে পায়।|He reads the wind by watching boats now. Torn sails become stitching practice for new boatmen.

সাদিয়া|Sadia
সাদিয়ার জন্মের দাওয়ায় পিঁপড়া গুড়ের দিকে লাইন ধরেছিল। তার ভাই গুড় সরিয়ে পথটি অক্ষত রেখেছিল।|Ants marched towards molasses beside Sadia's birth room. Her brother moved the pot and left their trail alone.
রাতের রান্নাঘরে পিঁপড়া দেখে সে ছাই দিয়ে আলাদা পথ রেখে দিল। সকালেই পরীক্ষা করতে এল।|She left an alternate route through ash for the kitchen ants and came back at sunrise to check.
মিষ্টির দোকানে এসে নিচু তাক ভিজে থাকতে দেখে সে মিষ্টিগুলো তুলে বাজার শেষে মেঝে ধোয়ার পালা ধরল।|At the sweet shop she raised the low shelves and took the floor washing shift after market.
বিয়ের মিষ্টির জন্য দুজন মাটির পাত্র বাছলেন। ফেরত দেওয়া হাঁড়ি আবার বিক্রেতার কাছে গেল।|They chose clay pots for their wedding sweets and returned the empties to the seller.
শিশু লুকিয়ে গুড় খেলে সে কড়া বকা দিল না। চুলার ধারে বসিয়ে গুড় মাপতে দিল।|When the child sneaked some molasses, she sat them by the stove to measure a batch instead of scolding.
দাঁত না থাকলেও জিলাপির ভাজার আওয়াজ শুনে সাদিয়া আঁচ কমাতে বলেন। শেষ হাঁড়ি নিজে গুনে দেন।|Sadia has lost her teeth, but the sound of frying tells her when to turn down the flame. She still counts the last pots.

রাকিব|Rakib
রাকিবের জন্মের রাতে মাদুরে বৃষ্টির গন্ধ ছিল। ছোট্ট রাকিব ধার খুলে গেলে আঙুল ঢুকিয়ে শুয়ে থাকত।|On the night Rakib was born the mat smelled of rain. As a child he fell asleep with a finger in its fraying edge.
ছেঁড়া মাদুরে নতুন পাতা ঢোকাতে গিয়ে সে রং ভুল করল, আর ওই দাগ দিয়ে মাদুরের দৈর্ঘ্য মাপল।|He patched a torn mat with the wrong colour and turned that stripe into a measuring mark.
পানিতে ভিজে থাকা মাদুরের দায় কার তা নিয়ে হাটে ঝগড়া হলে রাকিব প্রতিটি মাদুরের সঙ্গে শুকানোর সময় লিখে দিল।|After an argument over damp mats at market, he supplied the drying time with every mat he sold.
বিয়ের পরে তারা নতুন মাদুর কিনলেন না। পুরনোটির ফাটা ধার দুজনে রঙিন পাতা দিয়ে বুনলেন।|They left the new mats in the shop after marrying and wove a coloured edge on the old one together.
শিশু ঘর জুড়ে পাতা ছড়ালে রাকিব একটি রেখায় সেগুলি সাজাতে বলল। পরের মাদুরের নকশাটি সেখানেই তৈরি হলো।|When leaves scattered across the room, Rakib invited his child to line them up. That became the next mat's design.
হাত বাঁকতে চায় না বলে তিনি এখন ফিতা ধরে মাপ বলেন। ফাটা ধারটা তার ছাত্ররাই বোনে।|With stiff fingers he holds the tape and calls out measurements while his apprentices weave the torn edge.

ফারহান|Farhan
ধান মাড়াই শেষ হতেই ফারহানের জন্ম। পায়ের তালে ষাঁড় থামলে সেও ঘুম থেকে উঠত।|Farhan was born after the rice threshing. When the oxen stopped their rhythm, he woke with them.
মাড়াইয়ের মাঠে পা পিছলে পড়ে সে খড়ের পথ করল। ভেজা সকালে অন্যরাও ওই পথ নিল।|After slipping at the threshing floor he laid a straw path that everyone used on damp mornings.
মাড়াই শেষে ফারহান মেশিনের দাঁত গুনে দেখল দুটো ভাঙা। মজুরেরা এলে প্রথমে তাদের মেরামতি দেখাল।|Farhan counted two broken teeth on the thresher and showed the repair to the crew before starting work again.
সঙ্গীর হাতে খড়ের ফোস্কা দেখে তারা সন্ধ্যার পালা ছোট করল। মাড়াই শেষ হওয়ার পর সবাই বসে খেল।|When straw blistered his partner's hands they shortened the evening shift and shared a meal after threshing.
সন্তান ধানের খোসায় ছবি আঁকত। সে এক ঝুড়ি খোসা জমিয়ে দিল যাতে উঠান পরিষ্কার থাকে।|The child drew in rice husks. He saved them a basket and kept the yard clear.
মেশিনের দায় তরুণদের হাতে দিয়ে ফারহান খড়ের পথটুকু দেখেন। যেদিন মাটি ভেজা, মাড়াইয়ের আগে খড় বিছান।|He leaves the machine to younger hands and looks after the straw path, laying it before threshing on wet days.

ইসরাত|Israt
শীতের দুধের ভাঁড়ের পাশে কাপড়ে মুড়ে ইসরাতকে রাখা হয়েছিল। গরম ভাঁড় নামলে সে ভোর বুঝত।|Israt was bundled by the warm milk pot in winter. Its removal marked dawn for her.
দুধ ফোটাতে গিয়ে একবার তলা ধরল। সে কড়াই না লুকিয়ে দাগ দেখিয়ে আগুন কমানো শিখল।|The milk scorched once. She showed the mark instead of hiding the pan and learned to lower the flame.
দই জমাতে না পেরে সব ফেলে দেওয়ার আগে ইসরাত পাশের দুগ্ধকারের কাছে গেল। দ্বিতীয় চেষ্টা ভাগ করে খাওয়াল।|Before giving up on a failed batch of curd, Israt asked a neighbour for help and shared the second batch.
বিয়ের পর বাকি দুধ নিয়ে দুজনের ঝগড়া হয়। তারা পাত্রের ঢাকনায় কার কতটা তা দাগিয়ে রাখল।|After a quarrel over milk they marked each person's share on the pot lid.
শিশুর মাটির ভাঁড় ফেটে গেলে ইসরাত টিনের গামলায় সেটি তুলে দুধটুকু ধরল। পরের বার তারা ভাঁড় পরীক্ষা করল।|When the child's pot cracked Israt moved it to a basin to catch the milk. Next time they tested the pot first.
দইয়ের ওপর ফাটল দেখে এখন বুঝতে পারেন কতটা দেরিতে ঢাকনা পড়েছে। নতুনদের আগে সময় লিখিয়ে নেন।|From the cracks in the curd she can tell how late the lid went on. New workers begin by writing down the time.

শাকিল|Shakil
ঝড়ে ভেসে আসা একখানা দরজা মাথার ওপর তুলে শাকিলের পরিবার তার জন্মঘর শুকনো রেখেছিল।|Shakil's family propped up a door washed in by a storm to keep his birth room dry.
কাঠে হাতুড়ির দাগ দেখে সে জানতে চাইল কোন ঘরের ছিল। হাটে তিনজন তিন কথা বলল।|He asked which house the hammer-marked wood came from and heard three different answers at the market.
ঘর সারাতে পুরনো দরজা কিনে শাকিল গোপন দাগে মালিকের নাম পেল। নিজের দরজার দামটুকু দিয়ে সেটি ফিরিয়ে দিল।|Repairing a house, he found an owner's mark on a used door and paid to return it.
বিয়ে করে নিজের দরজায় সে তারিখ লিখতে চাইল। সঙ্গী বললেন তাঁর মায়ের বাড়ির নামটিও যোগ করতে।|He wanted a date on their new door. His partner asked him to put her mother's place name beside it.
সন্তান নদী থেকে ভেসে আসা টুকরো আনলে একসঙ্গে ধুয়ে দেখল। কারও চিহ্ন থাকলে ঘাটে খবর দিল।|When the child found driftwood, they washed it together and told the landing about any owner's marks.
এখন ছোটরা পুরনো দরজার চিহ্ন নিয়ে তাঁর কাছে আসে। শাকিল প্রতিটি গল্পের দুই দিক শোনেন।|Children bring old door marks to Shakil now. He hears both sides of each story.

রুমা|Ruma
কাশফুলের দিনে জন্ম বলে রুমার খেলার ঘরে সাদা ফুল ঝুলত। সে শুকনো ডাঁটাগুলো বাঁধতে শিখল।|Ruma was born in reed-flower season and grew up with white plumes in her playroom. She learned to tie their dry stems.
স্কুলের পথে জল এলে ডাঁটা ফেলে গভীরতা মাপল। ছোটরা আসার আগেই উঁচু বাঁকে একটি পতাকা রাখল।|When water covered the school path, she measured it with a reed and flagged the high turn before the children arrived.
নৌকায় রোগী নেওয়ার কাজে রুমা শুকনো ঘাটে সাদা পতাকা লাগাল। দূর থেকে মাঝি নিরাপদ নামার জায়গা দেখল।|Carrying patients by boat, Ruma put white flags on dry landings so the boatmen could see a safe place to stop.
বিয়েতে সে ফুলের বদলে ঘাটে হাতল বসাতে চাইল। দুজনের আত্মীয়রা একসঙ্গে বাঁশ বেঁধে দিল।|Asked about wedding flowers, she chose a handrail at the landing. Both families helped tie the bamboo.
শিশু পতাকা উল্টো করেছিল। রুমা তাকে সাথে নিয়ে জলের দিক দেখে সঠিক খুঁটিটি বাছল।|Her child turned a flag the wrong way. Ruma brought them along to look at the water and choose the proper post.
রুমা এখন উঠান থেকে নৌকা দেখে হাত নাড়েন। কোন পতাকা রাতে দেখা যায়, নতুনদের সঙ্গে বসে ঠিক করেন।|Ruma waves at the boats from her yard. With new crews, she works out which flags can be seen at night.

আদনান|Adnan
জন্মের সময় আদনানের কাপড়ে বৃষ্টি ঢুকেছিল। মা শুকনো মাটির ভাঁড়ে তখন একটি গামছা তুলে রেখেছিলেন।|Rain soaked Adnan's clothes at birth. His mother kept a dry towel in a clay pot after that.
জলের পাত্রে পোকা দেখে সে মুখ বন্ধ করে রাখল। পরে বুঝল পাশের মানুষটির হাত ভেতরে ঢুকতে পারছে না, তাই চোঙা বসাল।|He covered a water pot against insects. When a neighbour couldn't reach inside, he fitted a spout.
দূরপাড়ায় পানি বেচতে গিয়ে আদনান কলসির দাম ধরল, এক কাপ পানির দর ধরল না। মানুষ পাত্র ফেরত দিতে শুরু করল।|Selling water across the village, Adnan charged for the pots and offered cups free. People began bringing the pots back.
বিয়ের পরে শ্বশুরবাড়িতে কম পানি গেলে সে দুই পাড়ার পথে এক সারি কলসি রাখল। সঙ্গী গুনে পূর্ণ করে দিলেন।|When his in-laws ran short, he lined the lane with jars and his partner checked and filled them.
শিশু বৃষ্টির পানি ধরে চড়ুইয়ের তেষ্টা মেটাল। আদনান তাদের পাত্রের পাশে পাখিদের জন্য ছোট বাটি রাখল।|The child caught rain for sparrows. Adnan set a little bird bowl beside their pots.
এখন তিনি ভারী কলসি তোলেন না। চোঙা দিয়ে পানি গেলেই শব্দে বোঝেন কখন পাত্র পূর্ণ।|He no longer lifts heavy pitchers. From the spout's sound he knows when a pot is full.

তাসনিম|Tasnim
হাতে লেখা পঞ্জিকার পাশে তাসনিমের জন্মতারিখ লাল কালি দিয়ে বসানো হয়েছিল। সে পরে নিজের নামের দাগ ধরে মাস চিনল।|Tasnim's birth went in red ink beside a handmade calendar. She learned the months by finding her own mark.
ঈদের তারিখ নিয়ে দুই বাড়ির মত আলাদা হলে সে রাতের আকাশ দেখার গল্প দুটিই পঞ্জিকায় রাখল।|When two families disagreed about the date of Eid, she wrote down both accounts of the night sky.
হাটের সঙ্গে স্কুল পরীক্ষা মিলে গেলে তাসনিম দুই অনুষ্ঠানের সময় আলাদা করে মাইকে জানাল।|When school exams fell on market day, Tasnim announced separate hours for both over the loudspeaker.
বিয়ে থেকে ফেরার পর সঙ্গীর বাড়ির উৎসবগুলিও খাতায় যোগ করল। একই দিনে দুটো দাগ থাকলে দুই বেলায় যেত।|She added her partner's festivals after their wedding. If a day had two marks, they made two visits.
সন্তান প্রথম তারিখ লিখে ভুল করেছিল। সে কালি কাটল, কিন্তু পাশে ঠিক তারিখটি নিজের হাতেই লিখল।|Her child wrote a date wrong, struck it through, and wrote the correct one beside it independently.
চোখ আর লাল কালি চেনে না। তাসনিম তবু মাসের অনুষ্ঠান মুখে বলে দেন, শিশুরা নতুন খাতা লেখে।|Tasnim can no longer make out red ink. She still recites the month's events for children writing the new calendar.

সজল|Sajal
বৃষ্টির আগের মাটির গন্ধে সজলের জন্মঘর ভরে ছিল। সে পায়ের তলায় কাদা লাগলেই পা না ধুয়ে নকশা করত।|Earth smelled of rain in Sajal's birth room. As a child he made designs with muddy feet before washing them.
ধসের পর ভিটার চিহ্ন খুঁজে পেল না। শুকনো জমিতে পা দিয়ে সে পথের দাগ রেখে সবাইকে ডাকল।|After the bank collapsed he couldn't find the old house marks. He stamped a route on dry ground and called the family over.
চরে কাজ খুঁজতে এসে প্রথমে আশপাশের মাটি পরীক্ষা করল। ঘরের ধার ভেঙে যেতে পারে দেখে একটু দূরে খুঁটি তুলল।|Looking for work on the char, he tested the soil and moved his stakes back from an unstable edge.
সঙ্গীর সঙ্গে এসে পুরনো ঘরের ছবি দেয়ালে দিল। নতুন ভিটার ছবি বসাতে আরেকটি জায়গা ফাঁকা রইল।|Arriving with his partner, he hung up a picture of their old home and left a space for the new one.
শিশু শুকনো মাদুরে কাদা লাগালে সজল নিজের পুরনো পথের কথা বলল। দুজনে বাইরে পায়ের দাগ কাটল।|When the child tracked mud on a mat, he told them about the old trail and made footprints with them outside.
পা আর দ্রুত চলে না, তবু সে ভাঙনের শব্দ প্রথম চিনতে পারে। নতুন পরিবারকে শুকনো পথ বলে দেয়।|He walks slowly now but still recognizes the sound of erosion first. He tells arriving families the dry route.

মিতা|Mita
শিমের লতার পাশে মিতার জন্ম। ছোটবেলায় সে মাচার চিকন ডালে পাখির দোল বানাত।|Mita was born beside a bean vine. As a child she made birds a swing from twigs on the trellis.
বড় ঝড়ে মাচা পড়ে গেলে সে বীজ বেছে ফের বুনল। যে গাছ টিকে ছিল তার ডালটি নতুন মাচায় রাখল।|After a storm felled the trellis, she sowed again and kept the surviving vine on the new frame.
কাজের প্রথম দিন নতুন গ্রামের রান্নাঘর থেকে শিমের আঁটি ফেরত চাইল। সবাইকে নিয়ে বীজের হাঁড়ি তৈরি করল।|At her first job in the new village she asked the kitchen to save the bean pods and started a seed pot with her neighbours.
সংসারের উঠানে কে আগে পানি দেবে তা নিয়ে কথা কাটাকাটি হলো। দুজন মিলে লতার উল্টো পাশে কলসি রাখলেন।|They argued over the first watering and put a pitcher on the far side of the vine where both could reach it.
শিশু শিমের কোয়ায় নাম লেখার চেষ্টা করল। মিতা কাগজ দিল, আঁটি রাখার তিনটে খামও বানাল।|When the child tried to name the bean pods, Mita brought paper and made three envelopes for the seeds.
মাচা ওপরে তোলেন নাতিরা। কোন ডালটা ঝড়েও টিকেছিল, মিতা এখনও আঙুল তুলে দেখান।|Her grandchildren lift the trellis now. Mita still points out the branch that survived the storm.
""")
    private val field = listOf("""
রূপা|Rupa
আমার জন্ম আষাঢ়ে। মা বলেন, বৃষ্টির ছাটে ভেজা ধান আমার দোলনার নিচে মেলে দিতেন।|I was born in the rains. Mother says she dried damp paddy under my cradle.
ছিটেফোঁটা রোদ পেলেই মাদুর টানতাম। একদিন দেখি নিচের দানায় সাদা শিকড়।|I dragged that mat into every patch of sun. One day the bottom grains grew white tails.
সেই দানা ফেলে দিতে মন চায়নি। আমার প্রথম বীজতলা উঠল ভাঙা নৌকার খোলে।|I hated wasting them. My first seedbed grew in the hull of a wrecked boat.
বিয়ের সওগাত চাইলে বলেছিলাম, নৌকাটা সারাবে? দুজনে মিলে তলায় ছিদ্র বন্ধ করলাম।|For a wedding gift I asked for help mending the hull. We plugged every leak together.
মেয়ে তার নাম দিল চারা খেয়া। ভিটা ডুবলে ওর খেয়ায় পাড়ার বীজও তুলেছি।|Our girl named it the Seedling Ferry. When the yard flooded we took neighbours’ seed aboard.
এখন চোখে কম দেখি। নাতনি ঘাটে এসে ডাকে, মাঝি আপা, আজ কোন পাড়ে ধান দেব?|My eyes are dim now. At the landing my granddaughter calls, Captain, which bank needs rice today?

রেণু|Renu
রেণুর নাভির কাছে ছোট্ট দাগ। দাদি বলতেন, ভাঙা আইলের মতো বাঁকা।|Grandma said the little mark by Renu’s navel curved like a broken bund.
সত্যি আইল ভাঙল চৌদ্দ বছর বয়সে। একা ঝুড়ি টেনে সন্ধ্যা নামিয়ে ফেলল সে।|At fourteen she spent a whole evening hauling earth to a real breach alone.
পরদিন রেণু ঝুড়ি রাখল পথের মোড়ে। পথচারীর এক মুঠো করে মাটিতেই ফাঁক ভরল।|Next day she left baskets at the crossroads. A handful from each passerby closed the gap.
বিয়ের দিন দুই পাড়ার বরযাত্রী সেই সরু বাঁধে আটকাল। দুজন হেঁটেই ফিরল বাড়ি।|The wedding carts jammed on that narrow ridge. The newlyweds chose to walk home.
ছেলের স্কুলের পথও ওইখানে। দুজনে দুপাশে ঘাস বসাল যাতে পাড় আর না খসে।|Their son crossed it to school. Together they planted grass to hold both banks.
সাদা চুলের রেণু হাঁটতে বেরিয়ে কখনও ঝুড়ি পেলে আজও তাতে মাটি দেন।|White-haired Renu still drops earth into any basket she sees on her walk.

বিভা|Bibha
শিশু বিভার হাতের মুঠো খুললে সরিষা পাওয়া যেত। কোথায় পেত কেউ জানে না।|Baby Bibha kept mustard seeds in her fist. Nobody knew where she got them.
বড় হয়ে গোপন ভাঁড়টা খুলে দেখে পোকা। এক ভাঁড়ে সব রেখে কী ভুলটাই করেছিল!|Opening her secret jar years later she found beetles. All her treasure in one pot!
এখন বীজ ভাগ করে তিন উঠানে রাখে। আগুনের বছর তৃতীয় উঠান বাঁচিয়েছিল খেত।|She stores seed in three yards. In the year of the fire the third saved the harvest.
বিয়ের পর দূরের শ্বশুরবাড়িতে চিঠির খামে গেল এক চিমটি হলুদ দানা।|After the wedding a pinch of gold travelled by letter to her distant in-laws.
ফিরতি খাম খুলল মেয়ে। ওপারের ফুলে বসা মৌমাছি এঁকে পাঠিয়েছেন তার দাদু।|Her daughter opened the reply. Grandpa had drawn bees visiting the flowers there.
বিভার বয়স আশি। খামের ছবিটা এখন গ্রামের বীজঘরের দরজায় বড় করে আঁকা।|Bibha is eighty. The picture from that envelope fills the seed house door.

খোকন|Khokon
খোকনকে ঘুম পাড়াতে মা বলতেন, মাঠের কাকটা আজ কত ধান চুরি করল বল তো?|To lull Khokon to sleep Mother asked how much rice the crow had stolen today.
কাক তাড়াতে গিয়ে ছেলেটা দেখল ঠোঁটে লম্বা পোকা। সারাদিন বসে গুনল তেইশটা।|Sent to scare crows, he saw one carrying a grub. By dusk he had counted twenty-three.
তার খেতে তাই কাকতাড়ুয়ার মাথায় বসার ডাল। ধান পাকলেই কেবল টিন বাজায়।|His scarecrow wears a perch. He rattles a tin only when the grain ripens.
ঘরে নতুন বউ এসে টিনের আওয়াজে চমকাল। দুজন মিলে বানাল নরম বাঁশের খটখটি।|The din startled his bride. They made a gentler bamboo clapper together.
ছেলে তাতে তাল তুলে গাইতে লাগল। খোকন এবার পাখি গোনার কাজটা নিজেই নিল।|His boy found a rhythm and sang to it. Khokon took over the bird count himself.
বৃদ্ধ খোকনের জন্মদিনে সেই সুরে গান হয়। শেষ লাইনে সবাই মিলে কা কা করে।|At old Khokon’s birthday they sing that tune. Everyone caws for the last line.

লাবণী|Laboni
লাবণীর জন্মের দিন বাপের খাতায় এক লাইন লেখা ছিল, আজ লাঙল উঠল না।|Her father’s ledger marked Laboni’s birth with one line. No plough went out today.
কেন কাজ থেমেছিল জানতে চাইলে বাবা বললেন, তোকে কোলে নিয়ে ছুটি কাটিয়েছি।|Asked why work stopped, he said he took a holiday just to hold her.
ধান কাটার দলে মজুরির খাতা পেল লাবণী। অসুখে ছুটি নিলে ভাগ কাটা বন্ধ করল।|Keeping the reapers’ accounts, Laboni ended deductions for days lost to illness.
বিয়ের খরচ বাঁচিয়ে দুজনে মজুরদের ছুটির জন্য একটা ছোট তহবিল খুলল।|They trimmed their wedding bill to start a small fund for the crew’s time off.
সন্তান জন্মালে প্রথমবার নিজেই সেই টাকা নিল। খাতায় লিখল, কোলে নেওয়ার ছুটি।|At her child’s birth she drew on it herself. She wrote, Leave to hold a baby.
চশমা এঁটে আজও দুই খাতার পাতা মেলেন। বাবার এক লাইনের পাশে এখন কত নাম!|Through thick glasses she compares both books. So many names beside Father’s one line!

ইদ্রিস|Idris
ইদ্রিসের প্রথম খেলনা ছিল ফাটল ধরা কলস। ফুটো দিয়ে জল পড়লে হাততালি দিত।|Idris clapped at the drip from his first toy, a cracked water jar.
খরায় কুমড়োর মাচা শুকিয়ে গেলে কলসটা পুঁতে রাখল গোড়ায়। ভোরেও মাটি ভেজা!|When drought shrivelled the gourds he buried the jar by their roots. Still damp at dawn!
খেতের মালিক নতুন কলস কিনতে চাননি। ইদ্রিস কুমোরপাড়া থেকে বাতিল হাঁড়ি আনল।|The grower refused to buy jars. Idris fetched rejects from the potters’ lane.
বিয়ে হল কুমোরবাড়িতে। প্রথম ঝগড়া হল কোন হাঁড়ি এখনও বিক্রির যোগ্য তা নিয়ে।|He married into a potter’s family. Their first quarrel was over which pots could still sell.
মেয়ের বুদ্ধিতে পরীক্ষা হল। রাতভর যতটা জল চুইয়ে পড়ে তাই দেখে হাঁড়ি বাছাই।|His daughter suggested a test. They sorted pots by how much seeped out overnight.
হাঁটু বাঁকে না আর। মাচার নিচে বসে ইদ্রিস এখনও ফোঁটা পড়ার ছন্দে হাত বাজান।|His knees are stiff. Under the trellis Idris still claps along with the drops.

আলো|Alo
আলো জন্মানোর রাতে কুপি নিভে গেল। জোনাকির পেছনে ছুটতে শিখেই সে নামের মান রাখল।|The lamp went out at Alo’s birth. Chasing fireflies, she grew into her name, Light.
রাতে খেতে পথ হারিয়ে সে কলাগাছের গায়ে চুনের সাদা তির আঁকা শুরু করল।|Lost in the fields one night, she began painting white lime arrows on banana trunks.
কাটার মৌসুমে কুয়াশা নামল। আলোর দাগ দেখে গাড়োয়ানরা ধান নিয়ে ঘাটে পৌঁছাল।|Fog swallowed the harvest roads. Her signs guided the grain carts to the ferry.
বিয়ের আসর থেকে বাড়ি ফেরার পথে দুজনে আবিষ্কার করল উল্টো দিকে তির নেই।|Walking home from their wedding, the pair discovered no arrows pointed back.
শিশুকে নিয়ে বেরিয়ে মা ফেরার পথে আঁকল চাঁদ। ছোট হাতটা দিল পাশে তারা।|On walks with her child she painted moons for the way home. A tiny hand added stars.
আজ গ্রামের রাস্তা পাকা। আলো দিদার দরজায় তবু চাঁদ দেখলেই গাড়ি থামে।|The road is paved now. Drivers still stop at the moon on Granny Alo’s door.

সুফিয়া|Sufia
সুফিয়ার মা ধান ভানতেন। ঢেঁকির ফাঁকে ফাঁকে শোনা লাইনগুলোই তার প্রথম ছড়া।|Sufia’s first rhymes came in the pauses between strokes of her mother’s husking lever.
কিশোরী বয়সে অন্য গ্রামে গিয়ে শোনে একই ছড়ার শেষটা একেবারে আলাদা।|Visiting another village as a teenager she heard a wholly different ending.
রোয়ার দল নিয়ে ঘুরতে ঘুরতে সুফিয়া দুই সুরে দুই সারি চারা বসাতে শেখাল।|Leading transplanting crews she taught two rows to plant to the two tunes.
বিয়ের রাতে পালাগানে সঙ্গী জুড়ে দিল তৃতীয় সুর। সুফিয়া হেসে হার মানল।|Her spouse slipped a third tune into their wedding song contest. Laughing, she conceded.
ছেলে কথা বলে না। মায়ের তালে মাটিতে টোকা দিয়ে সে গোটা একটা পালা শোনাল।|Her son never spoke. Tapping his mother’s beat in the earth he performed a whole ballad.
গলা বসে গেছে সুফিয়ার। এখন পালা শুরু হলে মঞ্চের সামনে দুজনেই মাটি বাজায়।|Sufia has lost her voice. At performances both of them now drum on the ground.

বাসেদ|Based
বাসেদ ছোটবেলায় মাটির দলা ভেঙে খুঁজত হারানো পয়সা। পেত শুধু কেঁচো।|Little Based broke clods looking for a lost coin. All he found were worms.
মামার বালুর জমিতে কোদাল বসিয়ে বুঝল ওখানে কেঁচোও কেমন দুর্লভ।|Digging his uncle’s sandy plot taught him how rare even worms could be.
পাতা পচিয়ে মাটি বানাতে বাসেদ উঠানের এক পাশ নিল। ফিরল কেঁচো, ফলল লাউ।|He took one corner of the yard for leaf mould. The worms returned and gourds flourished.
বউয়ের ফুলের বাগানে গন্ধ যায় বলে দুজনে গর্তটা সরিয়ে নিল বাঁশঝাড়ে।|The smell reached his wife’s flowers. Together they moved the pit to the bamboo grove.
সার ছাঁকতে গিয়ে মেয়ে পেল ক্ষয়ে যাওয়া পয়সা। বাবা বলল, তোর প্রথম মজুরি।|Sifting compost his girl found a worn coin. Your first wages, he told her.
বয়স হলে নাতিরা শুধোয়, পয়সাটা কি তোমারই ছিল? বাসেদ বলেন, মাটির ছিল।|His grandchildren ask if the coin was his. Old Based says it belonged to the soil.

কণা|Kona
কণার জন্মের সময় উঠান ভরা লাল চাল। তার খেলার পুতুলের ভাতও ছিল লাল।|Red rice filled the yard when Kona was born. Even her dolls ate crimson rice.
হাটে সাদা চালের কদর দেখে বাড়ির শেষ লাল বীজটুকু আঁচলে লুকিয়ে আনল সে।|When white rice took over the market she hid the last red seed in her sari.
প্রথম ফলনে ক্রেতা জুটল না। কণা চাল গুঁড়ো করে ভাপা পিঠা বানিয়ে বেচল।|Nobody bought her first harvest. Kona ground it and sold steamed cakes instead.
বিয়ের ভোজে সেই পিঠা চেয়ে বসেন শাশুড়ি। দুজনে রাত জেগে নারকেল কুরিয়েছিল।|Her mother-in-law asked for those cakes at the wedding. They grated coconut all night.
শিশুর মুখে প্রথম ভাত দিতে গিয়ে কণা থামল। সাদা আর লাল মিশিয়ে দিল একসঙ্গে।|Kona paused at her baby’s first feeding and mixed the red grains with white.
চরের মেলায় এখন কত রঙের চাল! কণা ঠাকুমা প্রতি বছর অন্য রঙের পিঠা বাছেন।|So many colours at the island fair now! Granny Kona chooses a different cake each year.
""")
    private val farm = listOf("""
বকুল|Bokul
বকুলের জন্মের ভোরে গাভীও বাছুর দিল। মা দুজনের কপালেই কাজল পরালেন।|A calf arrived at dawn with Bokul. Mother marked both foreheads with kohl.
বাছুরটা বেচার দিন দড়ি লুকিয়েছিল বকুল। ক্রেতা চলে গেলেন খালি হাতে।|On sale day Bokul hid the tether. The buyer went home empty-handed.
দুধ বেচে সেই দেনা মেটাতে তিন বছর লেগেছে। এখন বাছুরের ভাগ আগে মাপে বকুল।|Milk sales took three years to settle that debt. Bokul measures the calf’s share first.
বিয়েতে পালকি চায়নি বকুল। সঙ্গীকে নিয়ে পুরনো গোয়ালের ছাদটা পাল্টে ফেলল।|Bokul gave up a wedding palanquin. The couple spent the money roofing the barn.
মেয়ের আঁকার খাতায় সবার মাঝখানে একটা গরু। ছবিটা বাঁধিয়ে রাখল বকুল।|Their daughter drew a cow at the centre of the family. Bokul framed it.
সন্ধ্যায় আজও ছবির নিচে বসে বকুল বলেন, ওই যে আমার যমজ বোন।|At dusk Bokul sits beneath the picture and says, There’s my twin sister.

দুলাল|Dulal
শৈশবে দুলাল হাঁসের পেছনে হেঁটে এমন দুলত যে নামই হয়ে গেল পাতিহাঁস।|Dulal waddled after the flock so faithfully that the children called him Duck.
সবাই হাসত বলে একদিন পুকুরেই গেল না। সেদিন শিয়াল নিল দুটো হাঁস।|Tired of teasing he stayed away from the pond one day. A fox took two birds.
পাহারা দিতে ফিরে এসে বাঁশিতে তিন টান দিল। এখন ওই ডাকেই পুরো পাল ফেরে।|Back on watch he tried three notes on a flute. Now the whole flock comes home to them.
বিয়ের পর সঙ্গী বাঁশি শিখে নিল। দুলাল পেল বহুদিনের শখের বিকেলের ঘুম।|His partner learnt the call after their wedding. Dulal finally got his afternoon nap.
ছেলে ভুল সুর বাজিয়ে পাশের বাড়ির হাঁসও আনল। সেদিন থেকে পাল দুটো একসঙ্গে চরে।|His son’s wrong note brought the neighbours’ ducks too. Both flocks have grazed together since.
এখন দাঁত পড়ে গেছে বলে বাঁশি বাজে না। হাঁসগুলো বুড়োর দোলানো হাঁটা ঠিকই চেনে।|He can no longer play with his missing teeth. The ducks still know that waddle.

মিনা|Mina
মিনার দাদি কানে শুনতেন না। সন্ধ্যায় নাতনি লণ্ঠন তুলে জানাত ছাগল ফিরেছে।|Mina raised a lantern at dusk to tell her deaf grandmother the goats were in.
এক সন্ধ্যায় আলো জ্বলল না। নিখোঁজ ছাগল খুঁজতে দাদি নিজেই বাগানে এলেন।|One evening there was no light. Grandma came to the orchard to find a missing goat.
ঝোপে আটকানো দড়িটা দেখে মিনা পরদিন থেকেই ঘেরা চারণভূমির জন্য জমি চাইল।|Finding the rope snagged in thorns, Mina petitioned for a fenced paddock.
তার বিয়েতে সবাই একটি করে বাঁশ দিল। সঙ্গীর সঙ্গে বেড়া বুনেই কাটল ফাল্গুন।|Each wedding guest gave a bamboo pole. The couple spent spring weaving a fence.
যমজ মেয়েরা বেড়ার ফাঁক দিয়ে পালিয়ে গেল। মা হেসে ওখানেই ছোট ফটক বসাল।|Her twins squeezed through a gap. Laughing, Mina put a little gate there.
পাকা চুলের মিনা রোজ সন্ধ্যায় ফটকে বাতি দেন। দাদির ভিটা থেকেও দেখা যায়।|Silver-haired Mina lights the gate each evening. It shines as far as Grandma’s old yard.

ফুলু|Fulu
ফুলুর জন্মের খবর নিয়ে ছুটতে গিয়ে মামা এক ঝুড়ি ডিম ভেঙেছিলেন।|Running to announce Fulu’s birth, Uncle smashed an entire basket of eggs.
হাটে প্রথম ডিম নিতে গিয়ে ফুলুও হোঁচট খেল। খড়ের আস্তরণে সবকটা বাঁচল।|Fulu stumbled on that first market trip too. A lining of straw saved every shell.
ডিম তোলার পর আলাদা খোপে রাখে ফুলু। খালি ঝুড়ির দামও এখন লোকে জিজ্ঞেস করে।|Fulu packs each egg in a woven pocket. Buyers now ask the price of the empty baskets.
বিয়ের পর সংসারের প্রথম বরাত এল শ্বশুরের কাছ থেকে। দাম নিতে খুব লজ্জা পেল ফুলু।|The first order after marriage came from a father-in-law. Fulu blushed at charging him.
ছেলের হাত দিয়ে পাওনা এল এক বস্তা খড়ে। ফুলু তাকে বিনিময়ের অঙ্ক শেখাল।|Payment came through Fulu’s son in straw. They worked out the barter rate together.
হাতে বাত ধরেছে। আজকাল ফুলু বুনতে বসে শুধু প্রথম খোপটা দেখিয়ে দেয়।|Arthritis has set in. These days Fulu weaves just the first pocket to show how.

রাশেদা|Rasheda
রাশেদা হামাগুড়ি দিত শীতের রোদে। পাশে ঘুমাত মায়ের অনাথ মেষশাবক।|Rasheda crawled in winter sunshine beside her mother’s sleeping orphan lamb.
বড় ভেড়ার ভিড়ে বাচ্চারা খাবার পেত না। স্কুলফেরতা মেয়ে বসে থেকে সেটা দেখল।|Watching after school she noticed the lambs losing every race to the feed.
কাঠের পাত্রের সামনে নিচু ফাঁক রাখল সে। বড়রা আর ছোটদের ভাগে মুখ দিতে পারল না।|She fitted a low opening over a trough. The bigger sheep could no longer reach in.
বিয়ের দিন ভোজেও ছোটরা ভিড়ে আটকাল। নবদম্পতি দাওয়ায় পাত পেতে ওদের ডাকল।|Children got lost in the wedding crowd too. The newlyweds set places on the veranda.
মেয়ে বড় হয়ে সেই দাওয়ায় পাঠশালা খুলল। রাশেদা ভেড়া সরিয়ে উঠান ছেড়ে দিল।|Her daughter opened a porch school. Rasheda moved the sheep to make a playground.
এখন নাতিদের ক্লাসে বসেন রাশেদা। প্রথম যে বানান শিখলেন তা নিজের নাম।|Now Rasheda sits in class with her grandchildren. The first word she spelt was her name.

জনি|Joni
জনির জন্মের পর বাবা দুধের হাঁড়ি নিয়ে শহরে যেতেন। ফিরতেন রাতের শেষ খেয়ায়।|After Joni’s birth his father sold milk in town and caught the last ferry back.
বাবার অপেক্ষায় ঘাটে বসে জনি শিখল কোন খেয়া কতক্ষণ দাঁড়ায়।|Waiting on the steps Joni learnt exactly how long each ferry stayed.
দুধ দোয়ার পালা এগিয়ে এনে ভোরের খেয়া ধরল সে। দুপুরেই সবাই বাড়ি ফিরল।|He moved milking up to catch the dawn crossing. Everyone was home by noon.
বিয়ের পর একবার খেয়া বন্ধ হল। দুজনে সেদিন উঠানেই ছানা কাটতে বসে গেল।|One day after the wedding the ferry stopped. The couple made curds in the yard.
ছেলে বলল, ছানা মিষ্টি হলে ভালো হয়। তার জন্মদিনেই প্রথম সন্দেশের বরাত এল।|Their boy wanted sweeter curds. His birthday brought their first order for sandesh.
বুড়ো জনি এখন শেষ খেয়ার মাঝিকে এক বাক্স সন্দেশ দিয়ে নিজেই বিদায় জানান।|Old Joni now sees off the last boatman with a box of sweets.

পদ্মা|Padma
পদ্মার শৈশব কেটেছে চর বদলাতে বদলাতে। প্রতিবার সঙ্গে যেত এক লাল মোরগ।|Padma spent childhood moving between islands. One red rooster always came along.
পাখিটা হারিয়ে গেলে নতুন দ্বীপে প্রথম রাত সে জেগে কাটাল। ভোরে ডাক এল ওপার থেকে।|When it vanished she stayed awake all night. Dawn brought a crow from across the water.
সেই থেকে পাল সরানোর আগে পদ্মা গুনে নেয় পায়ে বাঁধা রঙিন সুতোগুলো।|Ever since, Padma counts coloured ankle threads before moving a flock.
সংসার পাতার সময় স্বামী বলল, আর ভিটা বদলাব না। পদ্মা তবু খাঁচা ভাঁজ করে রাখল।|Her husband promised a permanent home. Padma kept the folding coop anyway.
ভাঙনের রাতে মেয়ে সেই খাঁচায় তুলল পড়শির মুরগি। নিজেদের পাল গেল নৌকায়।|On the night the bank fell her girl sheltered a neighbour’s hens in it. Their flock went by boat.
এখন ভিটা স্থির। পদ্মার পুরনো খাঁচায় চড়ুই ঢোকে বেরোয়, দরজা খোলাই থাকে।|The bank holds now. Sparrows visit Padma’s old coop through a door that stays open.

তপন|Tapan
তপন ছোটবেলায় মহিষের পিঠকে দ্বীপ ভাবত। পুকুরপাড়ে দাঁড়িয়ে নাম দিত একেকটার।|Tapan thought buffalo backs were islands. From the bank he gave each one a name.
বিলে জল কমে এলে এক মহিষ কাদায় আটকাল। টেনে তুলতে সারা পাড়া লাগল।|One got stuck when the marsh shrank. It took the whole lane to pull her out.
তপন শুকনো দিনে শক্ত মাটি খুঁজে খুঁটি পুঁতল। পাল নামল সেই পথ ধরেই।|In the dry months he marked firm ground with stakes. The herd followed that route.
বিয়ের পরে সঙ্গীর নৌকার পথ আটকাল খুঁটি। দুজন একসঙ্গে একটা ফাঁক মেপে নিল।|His stakes blocked his partner’s boat after marriage. Together they measured a channel.
মেয়ের ভূগোল বইয়ে মানচিত্র দেখে তপনও এঁকে দিল বিলের সব নিরাপদ পথ।|His daughter’s atlas inspired a map of every safe passage across the wetland.
তপনের স্মৃতি ঝাপসা। মানচিত্রে আঙুল রাখলে আজও মহিষগুলোর ডাকনাম মনে পড়ে।|Tapan’s memory fades. Touching the map still brings back the buffaloes’ nicknames.

কুশল|Kushal
কুশলের বাড়িতে ছাগলের ঘণ্টি সারারাত বাজত। নীরবতা পেলেই শিশুটি কেঁদে উঠত।|Goat bells rang all night at Kushal’s house. Silence made the baby cry.
একদিন এক ঘণ্টি থেমে গেল। খুঁজতে গিয়ে দেখে খোঁড়া ছাগলটা পথেই বসে আছে।|One bell fell silent. He found a limping goat sitting in the lane.
পায়ে কাঁটা বিঁধেছিল। এখন চরাতে নেওয়ার আগে সে পথের শুকনো ডাল সরায়।|A thorn had caught its hoof. He clears brittle branches before taking the herd out.
নতুন সংসারে দুজনে সেই ডাল জমিয়ে চুলা জ্বালাল। জ্বালানির খরচ অর্ধেক হল।|The newlyweds lit their stove with those branches. Their fuel bill halved.
ছেলের খেলনা গাড়িতে ঘণ্টি চাই। কুশল সেই থেমে যাওয়া ঘণ্টিটা খুঁজে বার করল।|His boy wanted a bell for a toy cart. Kushal dug out the one that had fallen silent.
এখন ছেলের আসল গাড়িতে চেপে হাটে যান কুশল। ঘণ্টিটা চালকের মাথার ওপরে দোলে।|Now Kushal rides his son’s real cart to market. The bell swings above the driver.

শিরিন|Shirin
শিরিনের জন্মদিনে নানি দই পাততেন। ঢাকনা তুলে দেখতে গিয়ে সে কত হাঁড়ি যে ভেঙেছে!|Grandma set yoghurt on Shirin’s birthdays. So many pots broke under curious fingers!
একবার দুধ কম পড়ায় নানি হাঁড়ি ছোট করলেন। শিরিনও ছোট ভাঁড় বানাতে শিখল।|Short of milk one year, Grandma used tiny pots. Shirin learnt to shape her own.
খামারের দুধ বড় দোকানে দিতে পারল না সে। ছোট ভাঁড়ে দই বেচল স্কুলের ছুটিতে।|A big shop turned down her milk. She sold little pots of yoghurt after school.
বিয়ের পর সঙ্গী শহরে যেতে চাইল। শিরিন এক মাসের বিক্রি দেখিয়ে থাকার কথা বলল।|Her partner wanted to move to town. Shirin made a case for staying with a month’s sales.
মেয়ে গেল শহরে পড়তে। ফেরার পথে নিয়ে এল মায়ের দইয়ের জন্য কাগজের ঢাকনা।|Their girl went away to study and brought back paper lids for her mother’s pots.
চুল সাদা হলেও জন্মদিনে এখনও ঢাকনা খোলেন শিরিন। এবার ভাঁড়টা নাতির হাতে।|White-haired Shirin still lifts a lid on her birthday. This time her grandson holds the pot.
""")
    private val market = listOf("""
জয়নাল|Zainal
জয়নালের দোলনা ঝুলত দোকানের কড়িতে। বাটখারার ঠোকাঠুকি ছিল ঘুমের গান।|Zainal slept under the shop rafters to the clink of iron weights.
এক বৃষ্টিতে কাঠের পাল্লা ফুলে উঠল। ক্রেতার অভিযোগ শুনে সে নিজেই মেপে দেখল গরমিল।|Rain swelled a wooden pan. A customer complained and he checked the error himself.
হাটের মাঝে দাঁড়িয়ে বাড়তি নেওয়া চাল ফেরত দিল। সেদিন বিক্রি কম, পরদিন লম্বা লাইন।|He returned the extra rice in public. Sales fell that day. Next morning there was a queue.
বিয়ের পরে দুজনের দোকান এক হল। পুরনো পাল্লা দুটো রইল পরস্পরকে যাচাই করতে।|Marriage joined two shops. They kept both scales to check one against the other.
ছেলের মাটির পাল্লায় ফুল মেপে জয়নাল বলল, এবার খালি পাত্রের ওজনটা বাদ দাও।|Weighing flowers on his boy’s clay scales he asked him to subtract the empty pot.
বৃদ্ধ জয়নাল এখন হাটে বসেন শুধু বিবাদ মেটাতে। তাঁর মজুরি এক কাপ চা।|Old Zainal comes to market to settle disputes. His fee is one cup of tea.

রতন|Ratan
রতনের প্রথম ঠিকানা ছিল ফেরিওয়ালার ঝুড়ি। মা এক পাশে তাকে আরেক পাশে লেবু রাখতেন।|Ratan’s first address was a pedlar’s basket. Mother balanced him against lemons.
কিশোর রতন হাঁক দিতে লজ্জা পেত। লেবু কেটে রাখলে গন্ধেই ক্রেতা থামত।|Too shy to call out, he sliced a lemon and let the fragrance stop buyers.
এক গরমে লেবু শুকিয়ে গেল। রতন নুন মেখে কাচের বোতলে তুলে আচার বেচল।|A hot spell shrivelled his stock. He salted the lemons and sold pickle in glass jars.
প্রথম সংসারে সঙ্গীর টক সয় না। এক বয়ামে গুড় দিয়ে সে নতুন স্বাদ পেল।|His spouse disliked sour food. A lump of jaggery in one jar changed the recipe.
মেয়ে দুই স্বাদের নাম দিল রোদ আর ছায়া। হাটে এখন ওই নামেই লোকজন ডাকে।|His girl named the flavours Sun and Shade. Customers now ask for them by name.
দাঁত নেই বলে আচার খান না রতন। বোতল খুলেই বলে দেন আজ গুড়টা কার খেতের।|Toothless Ratan skips the pickle. One sniff tells him whose cane sweetened it.

মমতা|Momota
মমতার জন্মের পরে পাড়া থেকে কত চাল ধার এসেছিল মা তা দেয়ালে দাগে রেখেছিলেন।|Mother marked the wall for every cup of rice borrowed when Momota was born.
চুনকামে দাগ গেল মুছে। মা আর মেয়ে বাড়ি বাড়ি গিয়ে বাকি হিসাব তুলল।|Whitewash erased everything. Mother and daughter rebuilt the accounts door to door.
ধারের দোকান খুলে মমতা এক কাগজে দুই রসিদ লিখে মাঝখানটা ঢেউ করে কাটে।|Extending credit, Momota writes twin receipts and cuts a wavy line between them.
বিয়ের বাজারের রসিদ মেলাতে গিয়ে দুজনে দেখল একই শাড়ির দাম দুবার লেখা।|Matching wedding receipts, the couple found the same sari charged twice.
ফেরত টাকায় কেনা খাতায় মেয়ে ছবি আঁকল। মমতা ছবির নিচেই তারিখ বসাল।|Their daughter drew in the notebook the refund bought. Momota dated each picture.
এখন হাত কাঁপে। মমতার এলোমেলো কাটা কাগজের দুই ধার তবু ঠিক মিলে যায়।|Her hands shake now. The two ragged edges of a receipt still fit exactly.

সহিদ|Sohid
সহিদ জন্মেছিল লোডশেডিংয়ের রাতে। বাবা দোকানের সব মোমবাতি বিলিয়ে দিয়েছিলেন।|Sohid arrived during a blackout. Father gave away every candle in the shop.
এক ঝড়ের সন্ধ্যায় শেষ মোমটি কে নেবে সেই নিয়ে দুই প্রতিবেশী ঝগড়া করল।|One stormy evening two neighbours argued over who would buy the last candle.
সহিদ মোম জ্বালিয়ে হাটের ছাউনিতে ঝোলাল। সেখানেই দুজনের বেচাকেনা শেষ হল।|He lit it under the market awning. Both neighbours finished trading there.
বিয়েতে আলো ভাড়া করার বদলে দুজনে কিনল হাটের জন্য একটা বড় হ্যাজাক।|The couple spent their wedding lighting budget on a pressure lamp for the market.
ছেলে দেখাল কাচে কালি জমেছে। সেদিন থেকে দোকান বন্ধের আগে দুজনের কাচ মোছার পালা।|His son spotted soot on the glass. Cleaning it became their closing ritual.
হাটে বিদ্যুৎ এসেছে। বুড়ো সহিদের বাতিটা তবু ঝড়ের রাতে সবার আগে জ্বলে।|The market has electricity. On storm nights old Sohid’s lamp still comes on first.

পলি|Poli
পলির শৈশবের পুতুলেরা সবাই দোকানি। কলাপাতার টাকা গুনে তার দুপুর কাটত।|Every doll Poli owned kept a shop. She spent afternoons counting banana-leaf money.
হাটে কাজে ঢুকে প্রথম দিন ভুল খুচরা দিল। রাতেই বাড়ি খুঁজে পয়সা ফিরিয়ে এল।|She gave wrong change on her first day. That night she traced the buyer and repaid it.
তার দোকানে এখন পাটির ওপর টাকা সাজানো হয়। দুপক্ষ গুনলে তবেই বাক্স খোলে।|Now money lies on a mat at her stall. The till opens only after both sides count.
সঙ্গী চোখে কম দেখে বলে বিয়ের পর পলি কয়েনের আলাদা খোপ বানিয়ে দিল।|Her spouse had poor sight. After the wedding Poli fitted separate coin slots.
মেয়ে চোখ বুজে আকার চিনতে শিখল। স্কুলের খেলায় সে পুরস্কার পেল এক বাক্স চক।|Their girl learnt shapes by touch and won a box of chalk at school.
পলি এখন সেই চক দিয়ে উঠানে ঘর কাটেন। নাতিদের দোকানে আবার কলাপাতার টাকা।|Poli draws stalls in chalk for her grandchildren. Banana leaves are money again.

কাদেরী|Kaderi
কাদেরী ছোটবেলায় বাবার কাপড়ের গোটায় লুকিয়ে থাকত। গন্ধে চিনত কোনটা তাঁতের।|Hiding among Father’s cloth rolls, Kaderi knew handloom cotton by smell.
একবার রঙিন কাপড় ধুতেই ছোট হল। হাটে ফেরত নিতে চাইল না কেউ।|A bright length shrank in the wash. Nobody at the market would take it back.
কাদেরী প্রতি থান থেকে এক টুকরো ধুয়ে ঝুলিয়ে রাখে। কতটা কমবে দেখেই ক্রেতা কাটায়।|Kaderi washes a swatch from each bolt and hangs it up so buyers can judge shrinkage.
বিয়ের শাড়ির বাড়তি পাড় দিয়ে দুজনে জানালার পর্দা সেলাই করেছিল।|Together they turned the spare wedding sari border into a curtain.
বাচ্চার উচ্চতা পর্দায় সেলাই করে রাখত কাদেরী। ধোয়ার আগে মাপ নিত দুবার।|Kaderi stitched the child’s height into that curtain, measuring twice before each wash.
সুচে সুতো পরাতে পারেন না আর। শেষ দাগের ওপর নাতি সেলাই করে দিল একটি পাখি।|Threading needles is hard now. A grandson embroidered a bird above the last mark.

নিতাই|Nitai
নিতাইয়ের জন্মদিন ঠিক জানা নেই। পঞ্জিকায় প্রথম আম ওঠার দিনটাই ধরে নিয়েছে সবাই।|Nobody knew Nitai’s birthday. They chose the day the first mangoes arrived.
কাঁচা আম পেকে হলুদ হবে ভেবে বস্তায় রেখেছিল সে। খুলে পেল থেঁতলানো ফল।|He packed green mangoes in a sack to ripen. They came out bruised.
হাটে কাঠের তাক বসিয়ে নিতাই নরম ফল আলাদা রাখে। সন্ধ্যায় সেগুলো যায় শরবতের দোকানে।|Nitai sorts soft fruit onto wooden shelves. At dusk it goes to the juice stall.
বিয়ের পর দুই বাগানের আম এল একই দিনে। উঠানে বসেই দুজনে আমসত্ত্ব বানাল।|Both orchards delivered on the same day after the wedding. They made mango leather in the yard.
ছেলে তারিখ লিখল প্রতিটি চাটাইয়ে। একটা তুলে রাখল বাবার জন্মদিনের জন্য।|His son dated each drying mat and saved one for Father’s birthday.
বুড়ো নিতাই এখন বছরে দুবার কেক কাটেন। দুই বাগানের আম যে দুই সময়ে পাকে!|Old Nitai cuts two cakes a year now. The orchards ripen weeks apart.

ময়ূরী|Moyuri
ময়ূরী বসে থাকত মায়ের চুড়ির ডালার পাশে। শব্দ শুনে ঘুম থেকে উঠে পড়ত সে।|Moyuri sat by her mother’s tray of bangles. Their chime woke her from naps.
মেলায় ভাঙা কাচে পা কাটার পর সে প্রতিদিন মাঠ ঝাঁট দিতে শুরু করল।|After cutting a foot on glass at the fair she began sweeping the grounds daily.
পুরনো চুড়ি ফেরত আনলে নতুন জোড়ায় ছাড় দেয় ময়ূরী। টুকরোগুলো যায় কারিগরের কাছে।|Return old bangles and Moyuri discounts a new pair. The pieces go back to the maker.
বিয়েতে দুজন মিলে বাছল সাদামাটা পিতল। কাচের ঝুনঝুনির অভাবটা থেকেই গেল।|They chose plain brass for their wedding. She missed the little glass chime.
মেয়ে পিতলে ছোট ঘুঙুর বেঁধে দিল। ময়ূরী কাজের ফাঁকে কবজি ঘুরিয়ে শোনে।|Her girl tied bells to the brass. Between sales Moyuri turns her wrist to listen.
এখন হাটের শেষে ঝাড়ুর শব্দ পেলে বুড়ি ঘুঙুর বাজিয়ে জানান, আমিও আসছি।|When the brooms come out at closing time her bells answer, I’m coming too.

সলিমা|Salima
সলিমার ছোটবেলায় হাটে বসার জায়গা ছিল না। মায়ের পাশে ইট পেতে বসত সে।|There were no seats at Salima’s market. She perched on a brick beside Mother.
দীর্ঘক্ষণ দাঁড়িয়ে এক বৃদ্ধা অজ্ঞান হলেন। নিজের ইট দুটো বাড়িয়ে দিল মেয়েটি।|An elderly shopper fainted after standing for hours. The girl offered both bricks.
দোকান পেয়ে প্রথম লাভেই বেঞ্চ কিনল সলিমা। বসতে হলে কিছু কিনতে হয় না।|Her first profit bought a bench. Sitting there never requires a purchase.
বিয়ের পর সঙ্গীও দোকানে এল। দুজনে বেঞ্চের নিচে রাখল ঠান্ডা পানির কলস।|Her partner joined the stall. They tucked a cool water jar under the bench.
ছেলের পড়ার সময় বেঞ্চে গল্প জমে। সে খাতায় লিখতে শুরু করল ক্রেতাদের কাহিনি।|Customers talked through her son’s study hour. He began writing their stories down.
বৃদ্ধা সলিমা সেই বেঞ্চে বসেই ছেলের বই পড়েন। প্রথম পাতায় দুটো ইটের ছবি।|Old Salima reads his book on that bench. Two bricks appear on the first page.

বরুণ|Barun
বরুণের জন্মের রাতে ঝড়ে হাটের চাল উড়ল। টিনের টুকরো দিয়ে বাবা নামফলক বানালেন।|A storm tore off the market roof at Barun’s birth. Father cut a sign from the tin.
স্কুলে বানান শিখেই সে ধরল দোকানের নামে একটা অক্ষর কম। নিজেই লিখে দিল।|Learning to spell, he spotted a missing letter on the sign and supplied it.
দূরের ক্রেতারা পথ ভুললে বরুণ ঘাট থেকে দোকান পর্যন্ত মাছের ছবি আঁকল।|When distant buyers lost their way Barun painted a trail of fish from the landing.
বিয়ের পর সঙ্গী খুলল সবজির দোকান। মাছের পাশে এবার আঁকা হল বেগুন।|His spouse opened a vegetable stall after marriage. An aubergine joined each fish.
ছেলে বলল মাছটা উল্টোদিকে সাঁতরাচ্ছে। বাবা প্রথমবার তির চিহ্ন জুড়ে দিল।|Their boy said the fish swam backwards. Father finally added arrows.
চুল পেকে গেছে বরুণের। নিজের দরজাতেও এখন নাতির আঁকা একটা হাসিমুখের মাছ।|Barun has gone grey. A smiling fish drawn by his grandson marks his own door.
""")
    private val fish = listOf("""
শাপলা|Shapla
শাপলার জন্ম বিলের ধারে। পাতার তলায় ছোট মাছ নড়লে সে ভাবত ফুল বুঝি হাঁটে।|Born by the marsh, Shapla thought flowers walked when fry stirred beneath the leaves.
ডাঁটা তুলতে গিয়ে একদিন হাতভরা পোনা উঠে এল। সেদিন খালি ঝুড়ি নিয়েই ফিরল সে।|A handful of fry came up with the stems one day. She took an empty basket home.
মাছ ধরার দলকে বলল, ওই কোণটা ছাড়ো। বর্ষা শেষে সেখানেই বড় কইয়ের ঝাঁক মিলল।|She persuaded the crew to spare that corner. By autumn it teemed with grown perch.
বিয়ের সকালে দুজন মিলে ওই কোণে গেঁথে দিল শাপলা আঁকা একটা ফলক।|On their wedding morning they planted a lily sign in the quiet corner.
মেয়ে ফলকে ছোট মাছ এঁকে দিলে দূরের মাঝিরাও বুঝল এখানে জাল ফেলা বারণ।|Her daughter added tiny fish. Even visiting crews understood to keep their nets clear.
বৃদ্ধা শাপলাকে আজও বিলে নিয়ে গেলে বলেন, দেখো দেখো, ফুল হাঁটছে।|Take old Shapla to the marsh and she still cries, Look, the flowers are walking!

নয়ন|Noyon
নয়নের বাবা চোখে দেখতেন না। ছেলের হাত ধরে ঘাটে এসে ঢেউ গুনতেন তিনি।|Noyon led his blind father down to the landing to count waves.
কুয়াশায় পথ হারিয়ে বাবার শেখানো প্রতিধ্বনি শুনে পাড় চিনেছিল নয়ন।|Lost in fog, Noyon recognised the bank by the echo Father taught him.
নৌকা নিয়ে মাছ ধরতে বেরিয়ে ঘাটে একটা ঘণ্টা রাখল সে। কুয়াশা নামলে পাহারাদার বাজায়।|Before fishing he hung a bell at the pier. The watchman rings it in fog.
সঙ্গী ওপারের মানুষ। বিয়ের পরে দুই ঘাটের ঘণ্টিতে দুই সুর বাঁধা হল।|He married across the river. They gave the bells on opposite banks different pitches.
ছেলে নৌকায় বসে সুর দুটো মিলিয়ে গান বাঁধল। বাবা বৈঠা দিয়ে তাল দিল।|His boy made a song of both notes. Father kept time with an oar.
নয়নেরও দৃষ্টি ক্ষীণ। এখন হাত ধরে ঘাটে আনে ছেলে, গানটা ধরেন তিনি।|Noyon’s sight has faded too. His son leads him to the pier and he starts the song.

জলি|Joli
জলির ছোটবেলার উঠানে পুকুর ঢুকে পড়ত। হাঁড়ি হাতে সে ঘরের ভেতরেই মাছ ধরত।|The pond spilled into Joli’s childhood yard. She caught fish indoors with a pot.
জল নেমে গেলে কাদায় আটকে থাকা মাছ ফেরাতে সবার আগে ছুটত সে।|When the water fell she ran to return fish stranded in the mud.
পুকুরে পোনা ছাড়ার আগে জলি পাড় উঁচু করে নিল। ফাঁক রাখল জাল দেওয়া নালায়।|Before stocking fry she raised the bank and left a screened drain.
বিয়ের বছর বন্যায় জাল ছিঁড়ল। রাতভর দুজনে পুরনো শাড়ি ধরে রাখল নালার মুখে।|A flood tore the screen the year she married. They held an old sari over the drain all night.
মেয়ে জিজ্ঞেস করল মাছ কি বেড়াতে চায় না? জলি তাকে নিয়ে নদীতে পোনা ছাড়ল।|Don’t fish like outings, her girl asked. They released fry into the river together.
এখন জলির ঘরে জল ওঠে না। পুরনো হাঁড়িটায় শাপলা ফুটিয়ে রেখেছে নাতনি।|The house stays dry now. Her granddaughter grows lilies in the old pot.

মুকুল|Mukul
মুকুলের জন্মের দিন দাদু জাল বুনতে ভুল করেছিলেন। মাঝখানে রয়ে গিয়েছিল বড় ফাঁস।|Grandfather missed a knot the day Mukul arrived. A big loop remained in the net.
সেই ফাঁসে মাছ পালানো দেখে মুকুল রেগে যায়। দাদু হেসে বলেন, কত বড় ছিল মাছটা?|Mukul fumed when a fish escaped. Grandpa smiled and asked how big it was.
আঙুলের চেয়েও ছোট মাছ নিয়ে হাটে লাভ নেই। এখন মুকুল মেপেই বড় ফাঁস রাখে।|Tiny fish brought pennies. Mukul now measures generous openings on purpose.
বিয়েতে পাওয়া কাঠের চিরুনি ভেঙে গেলে সঙ্গী সেটাকে জাল মাপার কাঠি করে দিল।|When a wedding comb broke his partner turned it into a mesh gauge.
ছেলে প্রথম জাল বুনে মাঝখানে লাল সুতো দিল। ভুল খুঁজতে বাবার সুবিধা হল।|His boy marked the centre of his first net in red. It helped Father find slips.
হাত কাঁপলে মুকুল দাদুর গল্প বলেন। বড় ফাঁসটা আদৌ ভুল ছিল কি না আজও সন্দেহ।|When his hands shake he tells Grandpa’s story. He still wonders if that gap was a mistake.

দীপু|Dipu
দীপুর প্রথম শব্দ ছিল বরফ। ঘাটে মাছের বাক্স খুললেই তার মুখে ওই এক ডাক।|Ice was Dipu’s first word. He shouted it whenever a fish box opened.
এক গরমে বরফ গলে বাবার মাছ নষ্ট হল। সে সারারাত খড় দিয়ে বাক্স মুড়ল।|Heat spoilt Father’s catch one summer. He spent a night wrapping boxes in straw.
মাছ তুলে এখন ঘড়ি দেখে দীপু। দুপুরের খেয়া ছুটলে কাছের হাটেই কম দামে ছাড়ে।|Dipu checks the clock on landing. Miss the noon ferry and he sells cheaper nearby.
বিয়ের পর দুজনে ঘাটের পাশে ছোট ছাউনি তুলল। প্রথম রোদটা সেখানেই আটকায়।|As newlyweds they put up a pier shelter to block the morning glare.
শিশুর জন্য ছাউনিতে দোলনা বাঁধল তারা। বাক্স খোলার শব্দেও তার ঘুম ভাঙে না।|They hung a cradle there. Even the clatter of opening boxes never woke the baby.
অবসরে দীপু ওই ছাউনিতে বরফকুচির শরবত বেচেন। শিশুরা এলেই চেনা ডাক দেন।|Retired Dipu sells iced drinks under that roof. Children still hear the old cry.

জুঁই|Jui
জুঁইয়ের মা চিংড়ি বাছতেন। ছোট জুঁই খোলস সাজিয়ে উঠানে নদীর বাঁক আঁকত।|While Mother sorted shrimp, Jui traced river bends in the yard with shells.
নদী বাঁক বদলালে পুরনো জায়গায় আর চিংড়ি পেল না সে। হাঁটতে হাঁটতে গেল মোহনা পর্যন্ত।|When the river shifted the shrimp vanished. She walked as far as the estuary.
জোয়ারের সময় লিখে রেখে জুঁই বুঝল কখন ফাঁদ তুলতে হবে। ছোট চিংড়ি ফিরিয়ে দেয় সে।|Tide notes taught Jui when to lift her traps. She returns the smallest shrimp.
দুই তীরের দুই বাড়ি। বিয়ের পর জোয়ার মেনেই ঠিক হত কোন রাতে কার মায়ের কাছে যাবে।|With a home on each bank the newlyweds let the tides decide whose mother to visit.
মেয়ে মায়ের খাতায় দিন আর রাতের জন্য সূর্য আর চাঁদ এঁকে দিল।|Her girl drew suns and moons in the tide book to distinguish day from night.
জুঁই আর মোহনায় যান না। ছোটদের খোলস সাজিয়ে দেখান নদী একদিন কোথায় ছিল।|Jui no longer walks to the estuary. She lays shells to show where the river used to run.

বাবর|Babor
বাবর শৈশবে বৈঠা ভেবে মায়ের খুন্তি নিয়ে পালাত। ডোঙা ছিল গোসলের গামলা।|Babor stole Mother’s spatula for an oar and sailed in the bath basin.
আসল ডোঙায় প্রথম দিন এক পাশেই সব জাল রেখেছিল। জল ঢুকতেই লাফ দিয়ে নামল।|He stacked his nets on one side on his first real trip and jumped out as water poured in.
এখন দুই পাশে সমান ঝুড়ি বেঁধে মাছ তোলে। এক ঝুড়ি ভরলে নৌকা ঘোরায়।|He lashes matching baskets to both sides. A full basket means time to turn back.
নতুন বউ প্রথম সফরে সঙ্গে যেতে চাইল। বাবর একটা ঝুড়ি নামিয়ে জায়গা দিল।|His bride wanted to join the first trip. Babor took a basket out to make room.
মেয়েকে সাঁতার শিখিয়ে তবে বৈঠা দিল সে। প্রথম দিন বাবাই ছিল যাত্রী।|He taught his daughter to swim before handing her an oar. He was her first passenger.
বুড়ো বাবর এখন ঘাটে ভাত রাঁধেন। হাতে সেই খুন্তি দেখে মাঝিরা বৈঠা চেয়ে বসে।|Old Babor cooks at the landing. Seeing the spatula, boatmen ask to borrow his oar.

কেয়া|Keya
কেয়ার জন্ম লবণাক্ত চরে। মিঠা পানির মাছ খেতে হলে মাসির বাড়ি যেতে হত।|Keya was born on a salty island. Freshwater fish meant a visit to Auntie.
বৃষ্টিতে ভরে ওঠা ডোবায় একদিন ছোট মাছ দেখে সে জলের স্বাদ বদলের কথা বুঝল।|Fry in a rain-filled hollow showed her how the water could change.
প্রথম মজুরি দিয়ে কেয়া পাড় মেরামত করল। নোনা ঢেউ আটকালে তবেই পোনা আনল।|Her first wages repaired the bank. Only when it held back the tide did she bring fry.
বিয়ের পাতে নিজের পুকুরের মাছ তুলে দুজনে মাসির জন্য বড় টুকরোটা রাখল।|Serving their pond fish at the wedding, the couple saved the biggest piece for Auntie.
ছেলে সমুদ্র দেখতে চাইল। মা তাকে দেখাল কোন খাঁড়ি দিয়ে নুন ঢোকে পুকুরে।|Her son wanted to see the sea. She showed him the creek that brought salt to the pond.
এখন কেয়া নিজেই সবার মাসি। মাছের লোভে কত শিশু আসে বর্ষার ছুটিতে।|Now everybody calls Keya Auntie. Children come for fish in the rainy holidays.

আবির|Abir
আবিরের ঘরে ভোর হত মাছের নিলাম শুনে। ছোটবেলায় ঘুমের ঘোরেও সে দর হাঁকত।|Fish auctions woke Abir’s house. As a boy he even bid in his sleep.
একদিন নিজের ধরা মাছ বেচতে গিয়ে ভিড়ে গলা হারিয়ে ফেলল ছেলেটা।|Selling his own catch for the first time, he lost his voice in the crowd.
আবির তাই মাছ গুনে ঝুড়িতে নম্বর দিল। নিলামে এখন আঙুল তুললেই চলে।|Abir counted the fish and numbered the baskets. A raised finger now suffices.
বিয়ের দিন সঙ্গী মজা করে এক আঙুল তুলল। এক নম্বর ঝুড়িতে সেদিন গাঁদা ফুল।|His partner raised a finger at their wedding. Basket one held marigolds that day.
মেয়ে নম্বর উল্টো লিখে ফেললে আবির রাগ না করে ঝুড়ির তলায় দাগ টেনে দিল।|When his girl reversed the numbers he drew a baseline under each to help her.
বয়সেও আবিরের হাঁক সবচেয়ে জোরে। তবে এখন ডাকটা শুধু খেলা শেষে নাতিদের জন্য।|Abir still has the loudest voice in old age. He saves it for calling grandchildren home.

সুবল|Subol
সুবলের জন্মের মাসে খাল শুকিয়ে গিয়েছিল। প্রথম নৌকাটা সে টেনেছে ধুলোর ওপর।|The canal dried up when Subol was born. He dragged his first boat through dust.
বর্ষায় জল এলেও মাছ এল না। মুখের কাছে কচুরিপানা জমে আছে দেখে বন্ধুদের ডাকল।|The rains brought water but no fish. Weeds choked the mouth, so he summoned friends.
খাল পরিষ্কার করে প্রথম যে রুই পেল সুবল সেটা আবার ছাড়ল। পেটে ডিম ছিল তার।|Clearing the channel brought a carp heavy with eggs. Subol let it go.
বিয়ের পর দুজনে নৌকায় করে খালের বাঁকে বাঁকে জমা আবর্জনা তুলে আনত।|After marriage the pair rowed the bends collecting rubbish caught in the reeds.
ছেলের খেলনা নৌকা ভেসে গেল নদী পর্যন্ত। সুবল বলল, এবার পথ সত্যিই খোলা।|His son’s toy boat drifted all the way to the river. The way is clear at last, he said.
মাথা ভরা সাদা চুল নিয়ে সুবল এখন পাড়ে বসে ছোট নৌকার দৌড়ের বিচার করেন।|White-haired Subol sits on the bank judging races between little boats.
""")
    private val wood = listOf("""
পলাশ|Palash
পলাশের জন্মে বাবা একটি গাছ বসালেন। দুজনের উচ্চতা মাপা হত একই বাঁশে।|Father planted a tree at Palash’s birth. One bamboo measured them both.
ঝড়ে গাছটি হেলে পড়লে ছেলেটি নিজের খেলার বাঁশ খুলে ঠেকনা দিল।|When a storm tilted the trunk he dismantled his goalposts to prop it up.
কাঠ কাটার প্রথম বায়না এল সেই গাছের। পলাশ শুকনো ডাল দেখিয়ে দর কমিয়ে নিল।|His first timber order was for that tree. Palash offered dead limbs at a lower price.
বিয়ের মণ্ডপ বাঁধল গাছের তলায়। দুজনে শর্ত দিল, গায়ে যেন পেরেক না পড়ে।|They held the wedding under its crown and asked the builders to use no nails.
ছেলে দোলনা চাইল। বাবা তার সঙ্গে মিলে চওড়া কাপড়ের ফিতে দিয়ে দড়ি বাঁধল।|His boy wanted a swing. Together they cushioned the rope with broad cloth bands.
পলাশ এখন খাটো হয়ে আসছেন। গাছের পাশে দাঁড়ালে নাতি বাঁশটা উল্টো করে ধরে।|Palash is shrinking with age. His grandson turns the measuring pole upside down.

চন্দন|Chandan
চন্দনের খেলনা ছিল করাতকলের ফেলে দেওয়া কাঠ। তাতে সে পেন্সিলে জানালা আঁকত।|Chandan played with sawmill offcuts, pencilling windows on them.
বাড়ির চাল উড়ে গেলে ছোট কাঠ জুড়ে দেখাল কী করে একটা বড় ফ্রেম হয়।|After the roof blew off he joined short scraps to demonstrate a full frame.
জল শুকিয়ে বাঁকা হবে বলে নতুন কাঠ সরিয়ে রাখে চন্দন। পুরনো কাঠেই দরজা বানায়।|Chandan stacks fresh timber to season against warping. Old boards make his doors.
বিয়ের পর ঘরে জানালা কম দেখে দুজনে একটা দরজার ওপরের অংশ খুলে দিল।|Their first room lacked windows. They made the top of one door swing separately.
সন্তান ওই আধখানা দরজায় দোকান খুলল। বাবা প্রথম ক্রেতা হয়ে কিনল কাঠের বাড়ি।|Their child opened a shop on the half door. Father bought a wooden house.
কাজ ছেড়ে এখন চন্দন রোজ জানালায় বসেন। কোলের খেলনা বাড়িতেও দরজা খোলে।|Retired Chandan sits by the window. Even the toy house on his lap has working doors.

মুকতা|Mukta
মুকতার জন্মের দিন উঠানের নিমে দোয়েল ডেকেছিল। মা গল্পটা রোজ শোনাতেন।|Mother told Mukta daily about the robin singing in the neem on her birth morning.
একদিন ডাল কাটতে গিয়ে বাসা পেল সে। পাখি উড়ে যাওয়া পর্যন্ত লাল কাপড় বেঁধে রাখল।|Finding a nest while pruning, she tied red cloth there until the young flew.
মজুরির দলে যোগ দিয়ে মুকতা গাছ বাছার আগে বাসা খোঁজার পালা চালু করল।|Joining a cutting crew, Mukta introduced a nest check before trees were marked.
বিয়ের উপহার হিসেবে দুজনে চাইল এক টুকরো জমি যেখানে পুরনো গাছ থাকবে।|For a wedding gift they asked for a strip of land where old trees could stand.
মেয়ের খাতায় একে একে উঠল সাত পাখির ছবি। অষ্টমটির নাম জানত না কেউ।|Seven birds appeared in her daughter’s notebook. Nobody could name the eighth.
চুল সাদা হলে মুকতা সেই ছবি নিয়ে স্কুলে গেলেন। শেষ নামটা লিখে দিল এক শিশু।|Years later silver-haired Mukta took the sketch to school. A pupil supplied the missing name.

রবি|Robi
রবি ছোটবেলায় বাবার নৌকার ফুটো গুনত। সবচেয়ে ছোট ছিদ্রেও রোদ ঢুকত।|Robi counted holes in Father’s boat. Even the smallest let sunlight through.
এক বর্ষায় পাট দিয়ে ফুটো বুজিয়ে সে আধপথে ফিরল। তক্তার ফাটল লম্বা হচ্ছিল।|One monsoon he patched a leak with jute and turned back halfway. The split was growing.
বাঁকা গুঁড়ি দেখে সবাই ফিরিয়ে দিলেও রবি নৌকার পাঁজরের জন্য তা তুলে রাখে।|Robi saves the crooked trunks other cutters reject for the ribs of boats.
সংসার শুরুর রাতে জোয়ারে উঠান ডুবল। দুজনে অসমাপ্ত নৌকায় বাসন তুলে রাখল।|A tide flooded their yard on the first night together. Dishes went into an unfinished hull.
ছেলে জিজ্ঞেস করল, নৌকার নাম কী? দুজনে হেসে লিখল ভাসা সংসার।|Their son asked the boat’s name. Laughing, they painted Our Floating Home.
এখন আর নদীতে নামেন না রবি। নৌকাটা উঠানে রেখে তার ভেতরেই রোদ পোহান।|Robi no longer goes out on the river. He suns himself in the boat drawn up in the yard.

কমলা|Komola
কমলা জন্মেছিল শীতের রাতে। শুকনো কাঠ না পেয়ে দাদি জ্বালিয়েছিলেন ভাঙা পিঁড়ি।|On the cold night Komola was born Grandma burnt a broken stool for lack of dry wood.
দাদির বসার জায়গা নেই দেখে কমলা প্রথম পিঁড়ি বানাল। চার পায়ের একটা বেশ ছোট।|Missing Grandma’s seat, Komola made a stool. One leg came out decidedly short.
কাঠের গুঁড়ি কাটার সময় এখন সে আগে থেকে পায়ার মাপ দাগিয়ে রাখে। অপচয়ও কমে।|She marks stool legs before cutting a log now. Fewer scraps remain.
বিয়েতে নিজের হাতে বানানো দুই পিঁড়িতে বসল দুজন। একটাও দুলল না।|They sat on two stools she made for their wedding. Neither wobbled.
শিশুর হাত ধোয়ার জন্য নিচু পিঁড়ি বানাতে গিয়ে প্রথম ভুলটার কথা মনে পড়ল।|Making a low step for her child to wash up, she remembered that first mistake.
কমলার নাতনি ছোট পায়ার নিচে কাঠ বসিয়ে দিয়েছে। দাদির পিঁড়িতে এখন বসেন তিনি।|Her granddaughter shimmed the short leg. Komola now sits on Grandma’s stool.

জহির|Johir
জহির প্রথম হাঁটতে শিখেছিল বাঁশের সাঁকো ধরে। নিচে জল দেখলে মাঝপথে বসে পড়ত।|Johir learnt to walk holding a bamboo rail. The sight of water made him sit halfway.
স্কুলে যাওয়ার তাড়া ছিল বলে একদিন চোখ সোজা রেখে পার হয়ে গেল সে।|Late for school one day, he looked straight ahead and made it across.
পুরনো সাঁকো বদলের কাজ পেয়ে জহির ছোটদের উচ্চতায় আরেকটা হাতল বসাল।|Hired to replace the crossing, Johir added a second rail at a child’s height.
বউয়ের বাড়ি ওপারে। বিয়ের দিন মাঝখানে দাঁড়িয়ে দুজনে নদী দেখল অনেকক্ষণ।|His bride lived across the stream. They lingered halfway on their wedding day.
ছেলে সাঁকোতে বসে পড়তেই বাবা পাশে বসল। তাড়াহুড়ো করে ওঠায়নি তাকে।|When his son sat down midway, Father joined him and waited until he was ready.
ঝুঁকে হাঁটেন জহির। ফেরার পথে নিচের হাতলটা এখন তাঁরই সবচেয়ে কাজে লাগে।|Johir walks stooped these days. The lower rail is the one he needs on his way home.

লিপি|Lipi
লিপির জন্মের খবর লেখা ছিল এক টুকরো কাঠে। বন্যায় কাগজের খাতা সব ভিজে গিয়েছিল।|A board recorded Lipi’s birth after the flood soaked every paper register.
কাঠে অক্ষর কাটতে শিখেই সে প্রথমে লিখল হারিয়ে যাওয়া গ্রামের নাম।|Learning to carve letters, she began with the name of the lost village.
গাছ কাটার পর যে চারা বসায় লিপি তার পাশে তারিখ খোদাই করা খুঁটি পোঁতে।|For every sapling she plants after felling, Lipi carves the date on a stake.
নতুন ঘরের ফলকে দুজনে দুই গ্রামের নাম লিখল। মাঝখানে থাকল নদীর ঢেউ।|Their new house sign carried both home villages with a wave between them.
মেয়ে জন্মের তারিখ নিজেই লিখতে চাইল। ভুল অঙ্কটা লিপি ফুল বানিয়ে দিল।|Her girl wanted to carve her own birthday. Lipi turned a mistaken digit into a flower.
পুরনো খুঁটি মাটিতে মিশেছে। বৃদ্ধা লিপি গুঁড়ির বেড় দেখে চারার বয়স আন্দাজ করেন।|The stakes have rotted away. Elderly Lipi estimates ages from the girth of trunks.

শঙ্কর|Shankar
শঙ্করের ঘুম ভাঙত মন্দিরের ঢাকে। বালিশে কাঠি ঠুকে সে সকাল ডাকত।|Temple drums woke Shankar. He answered by tapping sticks on his pillow.
পূজার আগে ঢাক ফাটলে কারিগরের পাশে বসে সে শিখল ফাঁপা কাঠের শব্দ।|A drum split before the festival. He learnt the voice of hollow wood beside its maker.
গাছ কাটতে গিয়ে গুঁড়িতে টোকা দেয় শঙ্কর। ফাঁপা হলে আলাদা রাখে বাদ্যের জন্য।|Shankar taps trunks at work. He sets hollow sections aside for instruments.
বিয়ের বাজনায় নিজের ঢাক শুনে সে থামল। সঙ্গী হাত ধরে টেনে নিল নাচের ভিড়ে।|He paused at his own drum’s sound during the wedding. His partner pulled him into the dance.
মেয়ে ঢাকের ভার সইতে পারল না। বাবা হালকা কাঠ খুঁজে ছোট ঢোল বানাল।|The drum was too heavy for his girl. He found lighter wood and built a smaller one.
উৎসবে এখন মেয়েই বাজায়। বৃদ্ধ শঙ্কর বিছানায় শুয়ে বালিশে কাঠি ঠোকেন।|His daughter plays the festival now. Old Shankar taps his pillow from bed.

বীথি|Bithi
বীথির ছোটবেলায় বাড়ির ঠিকানা ছিল তিন তালগাছের পরের ঘর। চিঠি ঠিকই আসত।|Bithi grew up in the house past three palms. Letters always found it.
বজ্রে এক তাল ভাঙতেই চিঠি যেতে লাগল অন্য বাড়ি। সে রাস্তার মোড়ে চারা বসাল।|Lightning took one palm and mail went astray. She planted a seedling at the turn.
কাঠ বিক্রির টাকা থেকে বীথি পথের গাছগুলোর জন্য বাঁশের খাঁচা কেনে।|Bithi spends part of her timber earnings on bamboo guards for roadside trees.
বিয়ের পর ঠিকানা পাল্টাল। দুজনে নতুন পথেও তিনটি তালের আঁটি পুঁতে দিল।|Marriage brought a new address. The couple buried three palm seeds beside the new lane.
দূরে পড়তে যাওয়া ছেলে খামে লিখল, তিন ছোট তালের পরের ঘর। ডাকপিয়ন হাসলেন।|Her son wrote from school to the house past three little palms. The postman smiled.
বীথির হাতে আজ বিদেশি খাম। ঠিকানা থেকে ছোট কথাটা কবে যে উঠে গেছে!|An overseas envelope reaches Bithi today. When did the word little disappear?

বাদল|Badol
বাদলের জন্মের সময় বৃষ্টি পড়ছিল টিনের চালে। ঝড় এলেই বাবা কুড়াল লুকিয়ে রাখতেন।|Rain drummed on tin at Badol’s birth. Father always put the axe away before storms.
ঝড় থামতেই ছুটে গিয়ে ঝুলন্ত ডাল দেখে ভয় পেল সে। বাবার সাবধানতা বুঝল।|Rushing out after a storm he saw a hanging limb and understood Father’s caution.
কাঠের দলে বাদল এখন সবার আগে পথ ঘিরে দেয়। শেষ ডাল নামলে তবেই দড়ি খোলে।|Badol ropes off the path for the crew and opens it only when the last limb is down.
বিয়ের দিন পথ বন্ধ পড়ল। বরযাত্রী নিয়ে ঘুরে যাওয়ার সিদ্ধান্ত নিল সে নিজেই।|A blocked road delayed his wedding. He led the procession on the long way round.
মেয়ের স্কুলের পথে বুড়ো গাছটা দেখে দুজনে বিকল্প পথের মানচিত্র এঁকে দিল।|Seeing an old tree on the school road, he and his daughter drew a detour map.
কুড়াল তুলে রেখেছেন বাদল। বৃষ্টি নামলে দাওয়ায় বসে নতুনদের ফেরার শব্দ শোনেন।|Badol has put away his axe. When it rains he listens from the porch for the young crew coming home.
""")
}
