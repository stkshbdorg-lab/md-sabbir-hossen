package com.sabbir.sonargram

import com.sabbir.sonargram.StoryArc.Character

/** Visiting specialists stay out of the population, housing and family simulation. */
object StoryCast {
    private val names = mapOf(
        "rahim" to "Old Rahim", "dadi" to "Grandmother Karima", "josim" to "Josim",
        "fatema" to "Fatema", "alam" to "Alam", "nurjahan" to "Nurjahan",
        "selim" to "Selim", "rojina" to "Rojina", "mahi" to "Mahi",
        "gofur" to "Gofur", "kader" to "Kader", "bina" to "Bina Das",
        "moyna" to "Moyna Begum", "shyamol" to "Shyamol Mondol", "tuli" to "Tuli Akter"
    )

    fun name(g: GameState, c: Character) = if (L10n.isEn(g)) names.getValue(c.id) else c.name

    private val memories = mapOf(
        "rahim" to Words("ছেলের উচ্চতা কাটা ছিল দরজার চৌকাঠে। শেষ ভাঙনে কাঠটা নিতে পারেননি। এখন কারও ঘর তুললে আগে দাগ কেটে দেন।",
            "The doorpost with his son's height marks went in the last collapse. Now he cuts the first notch in every new doorway."),
        "dadi" to Words("বোনের কাছ থেকে শেষ যে লাউটা পেয়েছিলেন, তার বীজে লাল সুতো বাঁধেন। কাউকে দিতে গেলেই হাত থেমে যায়।",
            "Red thread marks the seeds of the last gourd her sister gave her. Her hand hesitates every time she offers one."),
        "josim" to Words("বাবার শেষ জালটা আজও সেলাই করেন। মেয়েকে গিঁট শেখাতে গিয়ে বারবার পাঠ বদলান, পাছে সেও নদীতে নামে।",
            "He still mends his father's last net. When Mahi asks about knots, he changes the subject for fear she'll take to the river."),
        "fatema" to Words("মজুরির ধান মেপে একবার আধ সের কম পেয়েছিল। সেদিন থেকে আঁচলে গিঁট দিয়ে হিসাব রাখে।",
            "Once her wages came up half a seer of rice short. Ever since, she's kept a tally in the knots of her sari."),
        "alam" to Words("বাবার দোকান বন্ধের দিন বাকির খাতা পুড়েছিল। সেই ধোঁয়ার গন্ধ মনে পড়লেই নগদ টাকার দিকে হাত বাড়ায়।",
            "The credit book went up in smoke the day his father's shop closed. That smell still makes him reach for cash."),
        "nurjahan" to Words("তার মা সারা জীবন টিপসই দিয়েছেন। প্রথম বেতন দিয়ে মাকে একটা কলম কিনে দিয়েছিল। এখন চিঠির শেষে মায়ের সই আসে।",
            "Her mother used to sign with a thumbprint. Nurjahan spent her first pay on a pen for her. Her letters now come signed."),
        "selim" to Words("ছোটবেলায় ঘাটে ঘুমিয়ে পড়লে মা বৈঠায় দুবার ঠুকতেন। সেই ডাকটা এখনো সবচেয়ে আপন মানুষটির জন্য তুলে রাখে।",
            "When he fell asleep on the landing, his mother would tap twice on her oar. He saves that call for the person dearest to him."),
        "rojina" to Words("মায়ের রাতের ডাকের খাতায় ছুটির ঘর ছিল না। নিজের খাতায় প্রথমে ওই ঘরটাই এঁকেছে। তা ভরতে শেখা বাকি।",
            "Her mother's night ledger had no space for days off. Rojina drew that column first in her own book. She has yet to fill it in."),
        "mahi" to Words("খালার উঠানে কাঠি দিয়ে বাড়ি ফেরার পথ আঁকত। বৃষ্টি নামলেই নদী মুছে যেত। তাই এখন দুটো পথ আঁকে।",
            "She used to draw her way home in her aunt's yard. Rain washed the river away, so now she always draws two routes."),
        "gofur" to Words("প্রথম চালানে ঘাটে দুদিন আটকে সব মাছ পচেছিল। তারপর থেকে খালি নৌকা আর মুখের কথাকে সমান ভয় পায়।",
            "Two days at a blocked landing spoiled his first load of fish. He's been equally wary of empty boats and verbal promises ever since."),
        "kader" to Words("এক বন্যায় মায়ের শোধের রসিদ ভেসে যায়। একই ধার দুবার শোধ করতে দেখেছেন তাঁকে। তবু নিজের খাতার ভুল মানা কঠিন।",
            "His mother's receipt washed away and he watched her pay the same debt twice. He still struggles to admit mistakes in his own books.")
    )

    fun deepen(c: Character): Character {
        val memory = memories.getValue(c.id)
        return c.copy(backstoryBn = c.backstoryBn + " " + memory.bn,
            backstoryEn = c.backstoryEn + " " + memory.en)
    }

    val visitors = listOf(
        Character("bina", "বীণা দাস", "নদীপাড়ের ঘাটের হিসাবরক্ষক", "Riverside wharf clerk", 39,
            "বাবার পাটের আড়ত নদীতে গেছে। পুরনো দাঁড়িপাল্লার একটি বাটখারা দিয়ে এখন ভাঙনের দূরত্ব মাপার দড়ি টানটান রাখেন বীণা।",
            "The river took her father's jute depot. Bina uses a weight from his scales to hold taut the line that measures the retreating bank.",
            "আড়তের ঠিকানা বাঁচাতে গিয়ে শেখেন কীভাবে গোটা হাট সরিয়ে নিতে হয়।",
            "Trying to save one address, she learns how to move an entire market.", null),
        Character("moyna", "ময়না বেগম", "বিলের শাপলা সংগ্রাহক", "Water lily gatherer", 31,
            "শাপলার ডাঁটা বেচে সংসার চলে। ভাইয়ের জালে এক ভোরে শুধু পোনা উঠেছিল। সেদিন থেকে কোন পাতার নিচে কী নড়ে, খেয়াল করেন।",
            "Lily stems pay the bills. One dawn her brother's net came up full of fry. Since then she watches what stirs beneath each leaf.",
            "জেলেদের সঙ্গে বিবাদ মিটিয়ে বিলে পোনার জন্য এক কোণ ছেড়ে দেন।",
            "She makes peace with the fishers and sets aside a quiet nursery in the wetland.", null),
        Character("shyamol", "শ্যামল মণ্ডল", "লবণাক্ত চরের মিস্ত্রি", "Tank builder on Salty Char", 46,
            "এক জলোচ্ছ্বাসে পুকুর নোনা হলে শ্যামলের মা কলসি নিয়ে দুই ক্রোশ হাঁটতেন। টিনের চাল থেকে বৃষ্টির পানি ধরার নালা বানানো তাঁর কাছে শিখেছেন।",
            "After a surge turned the pond brackish, his mother walked miles with a pitcher. She taught him to fit rain gutters to tin roofs.",
            "নিজের ছাদের পানি থেকে পাড়ায় পাড়ায় মিঠা পানির ভাঁড়ার গড়েন।",
            "A single roof becomes the start of a network of rainwater stores.", null),
        Character("tuli", "তুলি আক্তার", "হাওরের ভ্রাম্যমাণ গ্রন্থাগারিক", "Haor boat librarian", 27,
            "বর্ষায় স্কুলের পথ ডুবে গেলে তুলি কদিন পরপর পাঠ্যবই বদলে আনত খেয়ায়। এখন পুরনো মাছের নৌকায় বই নিয়ে ঘোরে।",
            "When the road to school went under, Tuli swapped textbooks by ferry. Now she takes a library around the haor in a retired fishing boat.",
            "ধান তোলার দলের সঙ্গে মিলে বর্ষায়ও পাঠের পথ খোলা রাখে।",
            "She recruits the harvest crew to keep a school route open through the rains.", null)
    )
}
