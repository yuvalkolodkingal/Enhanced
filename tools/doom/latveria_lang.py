"""The words of Latveria's world lane (3.29), English and Hebrew side by side: its blocks, its people's names and what
they say. Writes /home/user/refs/lang/world.en_us.json and world.he_il.json (the lead merges them into the big files).
Every line the people say is checked to be at most 140 characters.
Run:  python3 tools/doom/latveria_lang.py"""
import json
import sys

OUT = '/home/user/refs/lang/world.%s.json'

ENTRIES = {}


def put(key, en, he):
    ENTRIES[key] = (en, he)


def lines(base, pairs):
    """A line with variants: <base>.1 .. .n (or <base> alone when there is one)."""
    if len(pairs) == 1:
        put(base, *pairs[0])
        return
    for i, (en, he) in enumerate(pairs, 1):
        put('%s.%d' % (base, i), en, he)


# ---- the blocks
put('block.enhanced.sovereign_statue', 'Doom Statue', 'פסל של דום')
put('block.enhanced.relic_conqueror_helm', "Kang the Conqueror's Helmet", 'הקסדה של קאנג הכובש')
put('block.enhanced.relic_caged_star', 'Cosmic Cube in a Glass Case', 'הקובייה הקוסמית בתיבת זכוכית')
put('block.enhanced.relic_broken_engine', 'Broken Fantastic Four Device', 'מכשיר שבור של ארבעת המופלאים')
put('block.enhanced.relic_fallen_crown', "Captured Hero's Helmet", 'קסדה של גיבור שנשבה')
put('block.enhanced.relic_shattered_blade', "Shattered Hero's Blade", 'להב מנופץ של גיבור')
put('block.enhanced.relic_chained_tome', 'Chained Book of Dark Arts', 'ספר כישוף אפל כבול בשרשראות')
put('block.enhanced.latveria_tapestry', "Doom's Family Tapestry", 'שטיח הקיר של משפחת דום')
put('block.enhanced.latveria_banner', 'Banner of Latveria', 'דגל לטבריה')
put('block.enhanced.latveria_lantern', 'Latverian Lantern', 'פנס לטברי')
put('block.enhanced.latveria_basket', 'Market Basket', 'סל שוק')

# ---- the universe
put('universe.enhanced.latveria', 'Latveria', 'לטבריה')
put('screen.enhanced.multiverse.latveria', 'Latveria', 'לטבריה')

# ---- the people's names
put('entity.enhanced.asgardian.latverian', 'Latverian', 'תושב לטבריה')
FOLK = [('Milan', 'מילן'), ('Vesna', 'וסנה'), ('Dragan', 'דראגן'), ('Mirela', 'מירלה'), ('Stefan', 'שטפן'), ('Ileana', 'איליאנה'),
        ('Bogdan', 'בוגדן'), ('Zora', 'זורה'), ('Radu', 'ראדו'), ('Katarina', 'קתרינה')]
for i, (en, he) in enumerate(FOLK):
    put('entity.enhanced.asgardian.latverian.%d' % i, en, he)
put('entity.enhanced.asgardian.latverian_vendor', 'Stall Keeper', 'מוכר בדוכן')
VENDORS = [('Old Magda', 'מגדה הזקנה'), ('Petar the Baker', 'פטאר האופה'), ('Ludmila', 'לודמילה'), ('Goran', 'גוראן')]
for i, (en, he) in enumerate(VENDORS):
    put('entity.enhanced.asgardian.latverian_vendor.%d' % i, en, he)
put('entity.enhanced.asgardian.doombot', 'Doombot', 'דומבוט')

# ---- the options (what the player asks)
put('npc.enhanced.option.latveria_doom', 'Tell me about Doctor Doom.', 'ספר לי על דוקטור דום.')
put('npc.enhanced.option.latveria_town', "What's life like here?", 'איך החיים פה?')
put('npc.enhanced.option.latveria_bye', 'Goodbye.', 'להתראות.')
put('npc.enhanced.option.latveria_throne', 'Where is he now?', 'איפה הוא עכשיו?')
put('npc.enhanced.option.latveria_reed', 'Reed Richards says Doom is wrong.', 'ריד ריצ\'רדס אומר שדום טועה.')
put('npc.enhanced.option.latveria_witches', 'Who are the masked women?', 'מי הנשים עם המסכות?')
put('npc.enhanced.option.latveria_deal', 'He makes deals?', 'הוא מציע עסקאות?')
put('npc.enhanced.option.latveria_castle', 'Tell me about the castle.', 'ספר לי על הטירה.')
put('npc.enhanced.option.latveria_better', 'So Doom is better than Reed?', 'אז דום יותר טוב מריד?')
put('npc.enhanced.option.latveria_afraid', 'Are you... afraid of him?', 'אתה... מפחד ממנו?')
put('npc.enhanced.option.latveria_statues', 'Why so many statues?', 'למה יש כל כך הרבה פסלים?')
put('npc.enhanced.option.latveria_food', 'Where can I get food?', 'איפה אפשר להשיג אוכל?')
put('npc.enhanced.option.latveria_doombots', 'Who are the metal guards?', 'מי השומרים ממתכת?')
put('npc.enhanced.option.latveria_four', 'What about the Fantastic Four?', 'ומה עם ארבעת המופלאים?')
put('npc.enhanced.option.latveria_trade', 'Show me your goods.', 'תראה לי מה יש לך.')
put('npc.enhanced.option.latveria_business', 'How is business?', 'איך העסקים?')
put('npc.enhanced.option.latveria_doombot_guard', 'What are you guarding?', 'על מה אתה שומר?')
put('npc.enhanced.option.latveria_doombot_bye', 'I am moving along.', 'אני כבר הולך.')

# ---- the townsfolk's own greetings (three each)
GREET = [
    [("Welcome to Latveria, the happiest land on Earth! Doom made it so. I'm smiling. See? Smiling.",
      'ברוך הבא ללטבריה, הארץ הכי מאושרת בעולם! דום עשה אותה כזאת. אני מחייך. רואה? מחייך.'),
     ("Oh! A stranger. Don't stand too close, the statues are watching. I mean, admiring. They admire us.",
      'אוי! זר. אל תעמוד קרוב מדי, הפסלים מסתכלים. כלומר, מעריצים. הם מעריצים אותנו.'),
     ('Good day, traveler. Long live Doom. I say it every hour. Out of love. Only love.',
      'יום טוב, נוסע. יחי דום. אני אומר את זה כל שעה. מאהבה. רק מאהבה.')],
    [("I'm Vesna, I sell nothing and I complain about nothing. Isn't Latveria wonderful?",
      'אני וסנה, אני לא מוכרת כלום ולא מתלוננת על כלום. לטבריה נפלאה, נכון?'),
     ('Shh, not so loud. Doom hears everything. And everything he hears is praise. Right?',
      'ששש, לא כל כך חזק. דום שומע הכול. וכל מה שהוא שומע זה שבחים. נכון?'),
     ('My children drew Doom today. All of them drew him perfect. They had to... I mean, wanted to.',
      'הילדים שלי ציירו היום את דום. כולם ציירו אותו מושלם. הם היו חייבים... כלומר, רצו.')],
    [('Dragan, blacksmith. I forge iron for the Doombots. Very good iron. I check it three times. Four.',
      'דראגן, נפח. אני מחשל ברזל בשביל הדומבוטים. ברזל טוב מאוד. אני בודק אותו שלוש פעמים. ארבע.'),
     ('You came through the gate? Brave. Or lucky. In Latveria, lucky is what Doom allows.',
      'נכנסת דרך השער? אמיץ. או בר מזל. בלטבריה, מזל זה מה שדום מרשה.'),
     ('Good weather today! Doom ordered the snow to be light. The snow obeyed. Everyone obeys.',
      'מזג אוויר טוב היום! דום הורה שהשלג יהיה קל. השלג ציית. כולם מצייתים.')],
    [("Hello, hello! Mirela. I knit scarves. Green ones. Only green ones. It's safer.",
      'שלום, שלום! מירלה. אני סורגת צעיפים. ירוקים. רק ירוקים. ככה יותר בטוח.'),
     ('Oh, a visitor! Please tell everyone back home that Latveria is perfect. Please. Please.',
      'אוי, אורח! בבקשה תספר לכולם אצלך שלטבריה מושלמת. בבקשה. בבקשה.'),
     ('My grandmother says the old king was kind. Then she says Doom is kinder. Then she stops talking.',
      'סבתא שלי אומרת שהמלך הקודם היה טוב לב. ואז היא אומרת שדום יותר. ואז היא מפסיקה לדבר.')],
    [("Stefan, at your service. I clean the statues. Every speck of snow, gone. They must shine for Him.",
      'שטפן, לשירותך. אני מנקה את הפסלים. כל פתית שלג, נעלם. הם חייבים לנצנץ בשבילו.'),
     ("You're not from here. I can tell. You still blink normally.",
      'אתה לא מפה. אני רואה. אתה עדיין ממצמץ רגיל.'),
     ('Greetings! Did you see the castle? Of course you did. You cannot not see the castle.',
      'שלום! ראית את הטירה? ברור שראית. אי אפשר לא לראות את הטירה.')],
    [("I'm Ileana. I sing in the choir. We have one song. It's about Doom. It's very long.",
      'אני איליאנה. אני שרה במקהלה. יש לנו שיר אחד. הוא על דום. הוא ארוך מאוד.'),
     ('Wait, are you a hero? Heroes come here sometimes. Their helmets stay. They don\'t.',
      'רגע, אתה גיבור? גיבורים מגיעים לפה לפעמים. הקסדות שלהם נשארות. הם לא.'),
     ("Lovely day, isn't it? Every day is lovely. That's the law.",
      'יום יפה, נכון? כל יום יפה. זה החוק.')],
    [('Bogdan. Woodcutter. The pines grow straight here. Even the trees know who rules.',
      'בוגדן. חוטב עצים. האורנים צומחים פה ישר. אפילו העצים יודעים מי שולט.'),
     ("A new face! Don't worry, the Doombots only stare at new faces for a week or so.",
      'פנים חדשות! אל תדאג, הדומבוטים בוהים בפנים חדשות רק שבוע בערך.'),
     ('Hello, friend. Have you praised Doom today? You should. Before lunch is best.',
      'שלום, חבר. כבר שיבחת את דום היום? כדאי. הכי טוב לפני ארוחת צהריים.')],
    [("Zora. I keep bees on my roof. Even the bees fly in the shape of his mask. I'm not joking. Please don't tell.",
      'זורה. אני מגדלת דבורים על הגג. אפילו הדבורים עפות בצורה של המסכה שלו. אני לא צוחקת. בבקשה אל תספר.'),
     ('Oh, you startled me! I thought you were... no. Nobody. Welcome!',
      'אוי, הבהלת אותי! חשבתי שאתה... לא. אף אחד. ברוך הבא!'),
     ("Good to see you! Latveria loves visitors. Doom says so. So it's true.",
      'טוב לראות אותך! לטבריה אוהבת אורחים. דום אומר ככה. אז זה נכון.')],
    [('Radu, clockmaker. I keep the tower clock exact. Doom is never late, so the clock is never late.',
      'ראדו, שען. אני שומר שהשעון במגדל יהיה מדויק. דום אף פעם לא מאחר, אז גם השעון לא.'),
     ('Hm? Oh, sorry, I was counting the Doombots. Habit. There are always more than yesterday.',
      'הממ? אה, סליחה, ספרתי את הדומבוטים. הרגל. תמיד יש יותר מאתמול.'),
     ("Welcome, stranger. Whatever you do, don't touch the statues' capes. Just... don't.",
      'ברוך הבא, זר. מה שלא תעשה, אל תיגע בגלימות של הפסלים. פשוט... אל.')],
    [("Katarina. I teach school. Today's lesson: why Doom is right. Tomorrow's lesson: the same.",
      'קתרינה. אני מורה. השיעור של היום: למה דום צודק. השיעור של מחר: אותו דבר.'),
     ('Oh, hello! You have kind eyes. Hide them. Kindness is suspicious here.',
      'אוי, שלום! יש לך עיניים טובות. תסתיר אותן. טוב לב זה חשוד פה.'),
     ('Welcome! Mind the ice on the cobbles. And mind your words. Mostly your words.',
      'ברוך הבא! תיזהר מהקרח על אבני המרצפת. ותיזהר במילים שלך. בעיקר במילים.')],
]
for i, pairs in enumerate(GREET):
    lines('npc.enhanced.latverian.p%d' % i, pairs)

lines('npc.enhanced.latverian.doom', [
    ('Doctor Doom is the greatest man who ever lived. Genius, sorcerer, king. And so handsome. Under the mask. Probably.',
     'דוקטור דום הוא האדם הכי גדול שחי אי פעם. גאון, מכשף, מלך. וכל כך יפה. מתחת למסכה. כנראה.'),
    ("Doom built our roads, our schools, our clock. He'd build the sun too, if it weren't already his.",
     'דום בנה לנו את הכבישים, את בתי הספר, את השעון. הוא היה בונה גם את השמש, אם היא לא הייתה כבר שלו.'),
    ('Doom is never wrong. When it seems he\'s wrong, it\'s because we haven\'t understood yet. We always understand later.',
     'דום אף פעם לא טועה. כשנראה שהוא טועה, זה כי עוד לא הבנו. תמיד מבינים אחר כך.'),
    ('He knows magic AND science. Nobody else can do both. Strange and Richards together are half a Doom.',
     'הוא יודע קסם וגם מדע. אף אחד אחר לא יכול את שניהם. סטריינג\' וריצ\'רדס ביחד הם חצי דום.'),
    ('*looks around* Doom is our protector. Our father. Our... please, can we talk about something else? I love him!',
     '*מסתכל סביב* דום הוא המגן שלנו. האבא שלנו. ה... בבקשה, אפשר לדבר על משהו אחר? אני אוהב אותו!'),
    ('Doom speaks of himself as Doom. Like a storm speaks of itself as the storm. You just listen.',
     'דום מדבר על עצמו בגוף שלישי, דום. כמו שסערה מדברת על עצמה. אתה פשוט מקשיב.'),
    ('They say he walked between worlds and came back. Of course he came back. Where would be better than here?',
     'אומרים שהוא הלך בין עולמות וחזר. ברור שהוא חזר. איפה יכול להיות יותר טוב מפה?'),
    ('Green is his colour. Green lanterns, green banners, green cloaks. I painted my door green. Twice. To be sure.',
     'ירוק זה הצבע שלו. פנסים ירוקים, דגלים ירוקים, גלימות ירוקות. צבעתי את הדלת שלי בירוק. פעמיים. ליתר ביטחון.'),
])
lines('npc.enhanced.latverian.throne', [
    ('On his throne, in the great hall of the black tower. Under the green window. With the witches. Always the witches.',
     'על כס המלכות שלו, באולם הגדול של המגדל השחור. מתחת לחלון הירוק. עם המכשפות. תמיד המכשפות.'),
    ('The tower, of course. Walk the avenue, climb the steps between the four statues, and the doors open. They always open.',
     'במגדל, ברור. לך לאורך השדרה, תעלה במדרגות בין ארבעת הפסלים, והדלתות נפתחות. הן תמיד נפתחות.'),
    ('His throne is so big you could fit three of me on it. Not that I would. Not that I thought about it.',
     'הכס שלו כל כך גדול שאפשר להושיב עליו שלושה כמוני. לא שהייתי עושה את זה. לא שחשבתי על זה.'),
    ('You want to SEE him? Most people want the opposite. You\'re either very brave or very new.',
     'אתה רוצה לראות אותו? רוב האנשים רוצים את ההפך. אתה או אמיץ מאוד או חדש מאוד.'),
    ('He sits up there and watches the whole town through that green window. Wave. He likes waving. I think.',
     'הוא יושב שם למעלה ורואה את כל העיר דרך החלון הירוק. תנופף. הוא אוהב שמנופפים. אני חושב.'),
])
lines('npc.enhanced.latverian.deal', [
    ('He offers every bold stranger the same choice: serve him and get power, or face him. Most choose to serve. The rest... chose.',
     'הוא מציע לכל זר נועז את אותה בחירה: לשרת אותו ולקבל כוח, או להתמודד מולו. רובם בוחרים לשרת. השאר... בחרו.'),
    ('Join him and he gives you a dark book, the witches\' power. But every day he asks for something. Every. Single. Day.',
     'תצטרף אליו והוא נותן לך ספר אפל, את הכוח של המכשפות. אבל כל יום הוא מבקש משהו. כל. יום. ויום.'),
    ('My cousin took the deal. Now he flies! But yesterday Doom asked for forty pumpkins. Have you tried to find forty pumpkins?',
     'בן הדוד שלי לקח את העסקה. עכשיו הוא עף! אבל אתמול דום ביקש ארבעים דלעות. ניסית פעם למצוא ארבעים דלעות?'),
    ('If you refuse him, he says "then face loss". I heard it once from across the square. I still hear it at night.',
     'אם מסרבים לו, הוא אומר "אז תעמוד מול אובדן". שמעתי את זה פעם מהצד השני של הכיכר. אני עדיין שומע את זה בלילות.'),
    ('They say if someone ever beat him, they could BECOME him. Nobody beat him. Obviously. I\'m just saying what they say.',
     'אומרים שאם מישהו אי פעם ינצח אותו, הוא יוכל להפוך להיות הוא. אף אחד לא ניצח אותו. ברור. אני רק אומר מה שאומרים.'),
])
lines('npc.enhanced.latverian.witches', [
    ('His three witches. Purple, green and orange. Masks with no eyes. Just black. They look at you anyway.',
     'שלוש המכשפות שלו. סגולה, ירוקה וכתומה. מסכות בלי עיניים. רק שחור. והן מסתכלות עליך בכל זאת.'),
    ("The witches can become anyone. A goat. A neighbour. You. So be nice to goats. And neighbours.",
     'המכשפות יכולות להפוך לכל אחד. לעז. לשכן. אליך. אז תהיה נחמד לעזים. ולשכנים.'),
    ('Last week my wife said something odd and her eyes were... wrong. Then she was a cat. Then she was my wife again.',
     'בשבוע שעבר אשתי אמרה משהו מוזר והעיניים שלה היו... לא בסדר. ואז היא הייתה חתולה. ואז שוב אשתי.'),
    ('They throw green fire, black orbs, whole storms of it. I saw it once from my window. I closed the window.',
     'הן זורקות אש ירוקה, כדורים שחורים, סערות שלמות של זה. ראיתי את זה פעם מהחלון. סגרתי את החלון.'),
    ('Nobody knows their names. Nobody asks. Asking is how you become a cat.',
     'אף אחד לא יודע איך קוראים להן. אף אחד לא שואל. ככה הופכים לחתול.'),
])
lines('npc.enhanced.latverian.reed', [
    ('Reed Richards? Ha! Reed Richards is always wrong. ALWAYS. Doom says so, and Doom checked.',
     'ריד ריצ\'רדס? הא! ריד ריצ\'רדס תמיד טועה. תמיד. דום אומר את זה, ודום בדק.'),
    ('Mister Fantastic? Mister Stretchy, more like. He bends because he has no backbone. Doom said that. It was very funny.',
     'מיסטר פנטסטיק? מיסטר גומי, יותר נכון. הוא מתכופף כי אין לו עמוד שדרה. דום אמר את זה. זה היה מצחיק מאוד.'),
    ('Richards did his math wrong once and Doom\'s face paid for it. He has been wrong every day since.',
     'ריצ\'רדס טעה פעם בחישוב והפנים של דום שילמו על זה. מאז הוא טועה כל יום.'),
    ('In school we learn two things about Reed Richards: he was wrong, and he is wrong. There is a test.',
     'בבית הספר לומדים שני דברים על ריד ריצ\'רדס: הוא טעה, והוא טועה. יש על זה מבחן.'),
    ('Reed Richards is so wrong that even when he says "good morning", it is not a good morning.',
     'ריד ריצ\'רדס כל כך טועה שגם כשהוא אומר "בוקר טוב", זה לא בוקר טוב.'),
    ('*whispers* Is it true he made a bridge to other worlds? ...Wrong! It was wrong! Doom\'s portals are better! *louder* MUCH better!',
     '*לוחש* זה נכון שהוא בנה גשר לעולמות אחרים? ...טעות! זה היה טעות! הפורטלים של דום יותר טובים! *בקול* הרבה יותר!'),
    ('We have a saying: "as wrong as Richards". We use it for spoiled milk. And for bad weather.',
     'יש לנו פתגם: "טועה כמו ריצ\'רדס". אומרים את זה על חלב מקולקל. ועל מזג אוויר רע.'),
    ('Doom could have been friends with Richards. Richards was wrong about that too.',
     'דום יכל להיות חבר של ריצ\'רדס. גם בזה ריצ\'רדס טעה.'),
])
lines('npc.enhanced.latverian.four', [
    ('The Fantastic Four? A stretchy man, an invisible woman, a boy on fire and a rock. Doom calls them "the family business".',
     'ארבעת המופלאים? איש גומי, אישה בלתי נראית, ילד בוער וסלע. דום קורא להם "העסק המשפחתי".'),
    ('Their machine is up in the castle hall. Broken. Doom keeps it on a pedestal so everyone remembers who won.',
     'המכונה שלהם נמצאת באולם של הטירה. שבורה. דום מחזיק אותה על עמוד כדי שכולם יזכרו מי ניצח.'),
    ('The rock one, the Thing? I almost liked him. Almost. Don\'t write that down.',
     'הסלע הזה, הדבר? כמעט חיבבתי אותו. כמעט. אל תרשום את זה.'),
    ('Four of them against one Doom, and they still need a rocket. Doom only needs Doom.',
     'ארבעה מהם נגד דום אחד, ועדיין הם צריכים טיל. דום צריך רק את דום.'),
    ('They visit sometimes, uninvited. The Doombots have a special greeting for them. It\'s loud.',
     'הם מגיעים לפעמים, בלי הזמנה. לדומבוטים יש קבלת פנים מיוחדת בשבילם. היא רועשת.'),
])
lines('npc.enhanced.latverian.praise', [
    ('Better? Doom is better than Reed, better than Stark, better than everyone, better than better itself!',
     'יותר טוב? דום יותר טוב מריד, יותר טוב מסטארק, יותר טוב מכולם, יותר טוב מהמילה "יותר טוב" עצמה!'),
    ('Doom is the best. The best king, the best scientist, the best sorcerer. I would say it even if nobody was listening. Is anyone listening?',
     'דום הכי טוב. המלך הכי טוב, המדען הכי טוב, המכשף הכי טוב. הייתי אומר את זה גם אם אף אחד לא מקשיב. מישהו מקשיב?'),
    ('*eyes wide* Of course! Doom is the greatest! Write that in your book. In big letters. Green ones.',
     '*עיניים פעורות* ברור! דום הכי גדול! תכתוב את זה בספר שלך. באותיות גדולות. ירוקות.'),
    ('Reed has a family. Doom has a NATION. Do the math. Reed couldn\'t.',
     'לריד יש משפחה. לדום יש אומה. תעשה את החשבון. ריד לא הצליח.'),
    ('Every morning I wake up and think: how lucky I am to live under Doom. Then I think it again, louder, in case.',
     'כל בוקר אני מתעורר וחושב: כמה מזל יש לי שאני חי תחת דום. ואז אני חושב את זה שוב, יותר חזק, ליתר ביטחון.'),
    ('Doom is perfect. His armour is perfect. His cape is perfect. His posture! Have you seen his posture?',
     'דום מושלם. השריון שלו מושלם. הגלימה שלו מושלמת. היציבה שלו! ראית את היציבה שלו?'),
    ('Better? Ha! Doom beat a god once. Reed beat a toaster. Badly.',
     'יותר טוב? הא! דום ניצח פעם אל. ריד ניצח טוסטר. בקושי.'),
    ('I love Doom. My wife loves Doom. My goat loves Doom. The goat is very sincere.',
     'אני אוהב את דום. אשתי אוהבת את דום. העז שלי אוהבת את דום. העז מאוד כנה.'),
])
lines('npc.enhanced.latverian.afraid', [
    ('Afraid? Me? No! Ha ha! No. *glances at the statue* ...Why would you ask that so loudly?',
     'מפחד? אני? לא! הה הה! לא. *מציץ בפסל* ...למה אתה שואל את זה כל כך בקול?'),
    ('Afraid is a strong word. I prefer "respectfully trembling".',
     'מפחד זו מילה חזקה. אני מעדיף "רועד מתוך כבוד".'),
    ('I am not afraid. My knees are shaking because of the cold. It is very cold. Always. Since he came.',
     'אני לא מפחד. הברכיים שלי רועדות בגלל הקור. קר מאוד. תמיד. מאז שהוא הגיע.'),
    ('*whispers* Please don\'t ask that near the Doombots. They write things down. They don\'t even have pens.',
     '*לוחש* בבקשה אל תשאל את זה ליד הדומבוטים. הם רושמים דברים. ואין להם בכלל עטים.'),
    ('No no no. We love him. Love! Look at my smile. This is a happy smile. It has been on my face for six years.',
     'לא לא לא. אנחנו אוהבים אותו. אוהבים! תסתכל על החיוך שלי. זה חיוך שמח. הוא על הפנים שלי כבר שש שנים.'),
    ('Fear is for those who break the rules. I follow all of them. Even the new ones. Even the ones tomorrow.',
     'פחד זה בשביל מי ששובר את החוקים. אני שומר על כולם. גם על החדשים. גם על אלה של מחר.'),
    ('*long pause* ...Lovely weather we\'re having.',
     '*שתיקה ארוכה* ...מזג אוויר נחמד יש לנו.'),
])
lines('npc.enhanced.latverian.castle', [
    ('Castle Doom. One black tower, taller than the mountains want to admit. The green window watches day and night.',
     'טירת דום. מגדל שחור אחד, גבוה יותר ממה שההרים מוכנים להודות. החלון הירוק צופה יום ולילה.'),
    ('Look at the line of green light down the middle. At night it glows so bright we don\'t need candles. Doom thinks of everything.',
     'תסתכל על פס האור הירוק באמצע. בלילה הוא זוהר כל כך חזק שלא צריך נרות. דום חושב על הכול.'),
    ('Inside there\'s a hall full of trophies. Kang the Conqueror\'s helmet! A cube that glows! Helmets of heroes who visited.',
     'בפנים יש אולם מלא שללים. הקסדה של קאנג הכובש! קובייה שזוהרת! קסדות של גיבורים שבאו לבקר.'),
    ('There\'s a tapestry of his mother in there, holding little Victor over the world. The only soft thing in the whole tower.',
     'יש שם שטיח קיר של אמא שלו, מחזיקה את ויקטור הקטן מעל העולם. הדבר הרך היחיד בכל המגדל.'),
    ('Built in one night, they say. By Doom. Alone. With magic. And with a lot of Doombots. But mostly Doom.',
     'נבנה בלילה אחד, אומרים. על ידי דום. לבד. עם קסם. ועם הרבה דומבוטים. אבל בעיקר דום.'),
])
lines('npc.enhanced.latverian.statues', [
    ('Four round the tower, two in the square, and more coming. You can never have too many statues of Doom. That\'s also the law.',
     'ארבעה סביב המגדל, שניים בכיכר, ועוד בדרך. אי אפשר שיהיו יותר מדי פסלים של דום. גם זה החוק.'),
    ('The statues remind us he is always here. Even when he isn\'t. Especially when he isn\'t.',
     'הפסלים מזכירים לנו שהוא תמיד פה. גם כשהוא לא. בעיקר כשהוא לא.'),
    ('One statue has its hand raised. People say it\'s a greeting. I think it\'s a warning. A friendly warning.',
     'לפסל אחד יש יד מורמת. אנשים אומרים שזה ברכה. אני חושב שזו אזהרה. אזהרה ידידותית.'),
    ('I once sneezed near a statue. I apologised to it. Just in case.',
     'פעם התעטשתי ליד פסל. התנצלתי בפניו. ליתר ביטחון.'),
])
lines('npc.enhanced.latverian.town', [
    ('Life is good! Warm bread, clean streets, no crime. None. Crime is... not an option.',
     'החיים טובים! לחם חם, רחובות נקיים, בלי פשע. בכלל. פשע זה... לא אפשרות.'),
    ('Snow on the roofs, lanterns in the streets, the market every day. And the tower over everything. Watching. Lovingly.',
     'שלג על הגגות, פנסים ברחובות, שוק כל יום. והמגדל מעל הכול. מסתכל. באהבה.'),
    ('We have the best clock tower in Europe. It is never wrong. Unlike certain Richardses.',
     'יש לנו מגדל השעון הכי טוב באירופה. הוא אף פעם לא טועה. לא כמו ריצ\'רדסים מסוימים.'),
    ('It\'s quiet here. Very quiet. People don\'t argue. People don\'t really... talk loudly. It\'s peaceful!',
     'שקט פה. מאוד שקט. אנשים לא מתווכחים. אנשים לא באמת... מדברים בקול. זה שליו!'),
    ('In winter the whole valley is white and the tower is black, and it looks like a painting. A painting by Doom.',
     'בחורף כל העמק לבן והמגדל שחור, וזה נראה כמו ציור. ציור של דום.'),
    ('We used to have taxes. Now we have "gifts". The gifts are mandatory.',
     'פעם היו לנו מיסים. עכשיו יש לנו "מתנות". המתנות הן חובה.'),
])
lines('npc.enhanced.latverian.food', [
    ('The market by the fountain! Apples, bread, pies. Pay in emeralds. Doom likes green, so money is green too.',
     'השוק ליד המזרקה! תפוחים, לחם, פשטידות. משלמים באמרלדים. דום אוהב ירוק, אז גם הכסף ירוק.'),
    ('Old Magda sells the best apples. Petar\'s bread is warm all day. Doom tasted it once and didn\'t complain. A miracle!',
     'מגדה הזקנה מוכרת את התפוחים הכי טובים. הלחם של פטאר חם כל היום. דום טעם אותו פעם ולא התלונן. נס!'),
    ('Go to the stalls with the striped awnings. If you have wheat or potatoes, they\'ll buy them. Everyone needs to eat. Even Doombots. No, wait.',
     'לך לדוכנים עם הסוככים המפוספסים. אם יש לך חיטה או תפוחי אדמה, הם יקנו. כולם צריכים לאכול. אפילו דומבוטים. לא, רגע.'),
    ('Try the honey cake. It\'s Latveria\'s pride. The second pride. The first pride is Doom.',
     'תטעם את עוגת הדבש. היא הגאווה של לטבריה. הגאווה השנייה. הגאווה הראשונה זה דום.'),
    ('The market is in the big square, before the castle. You can\'t miss it. You can\'t miss anything here, really.',
     'השוק בכיכר הגדולה, לפני הטירה. אי אפשר לפספס. אי אפשר לפספס פה שום דבר, באמת.'),
])
lines('npc.enhanced.latverian.doombots', [
    ('Doombots. Doom\'s iron guards. They look like him, a little. A lot. They never sleep. Neither do I, lately.',
     'דומבוטים. השומרים מברזל של דום. הם קצת דומים לו. הרבה. הם אף פעם לא ישנים. גם אני לא, לאחרונה.'),
    ('Some say one of them IS Doom, and you never know which. So be polite to all of them.',
     'יש שאומרים שאחד מהם הוא דום עצמו, ואף פעם לא יודעים מי. אז תהיה מנומס לכולם.'),
    ('They stand at the gate, at the square, at the castle doors. They don\'t blink. They don\'t have eyelids.',
     'הם עומדים בשער, בכיכר, בדלתות הטירה. הם לא ממצמצים. אין להם עפעפיים.'),
    ('A Doombot helped me carry my groceries once. Then it reported the groceries. I don\'t know to whom.',
     'דומבוט עזר לי פעם לסחוב קניות. ואז הוא דיווח על הקניות. אני לא יודע למי.'),
    ('Their eyes glow green at night. It\'s comforting. Very comforting. I sleep under the blanket.',
     'העיניים שלהם זוהרות בירוק בלילה. זה מרגיע. מאוד מרגיע. אני ישן מתחת לשמיכה.'),
])

# ---- the stall keepers
VGREET = [
    [('Apples! Red as a hero\'s helmet in Doom\'s hall! Fresh from the valley!', 'תפוחים! אדומים כמו קסדה של גיבור באולם של דום! טריים מהעמק!'),
     ('Come, come, best apples in Latveria. Doom-approved. Probably. Nobody asked him.', 'בוא, בוא, התפוחים הכי טובים בלטבריה. באישור דום. כנראה. אף אחד לא שאל אותו.')],
    [('Bread! Warm bread! Baked at dawn, as Doom commands. He commands dawn too.', 'לחם! לחם חם! נאפה עם עלות השחר, כמו שדום מצווה. הוא מצווה גם על השחר.'),
     ('Fresh loaves, honey cakes, pies. Pay in emeralds, smile while you pay.', 'כיכרות טריות, עוגות דבש, פשטידות. משלמים באמרלדים, מחייכים כשמשלמים.')],
    [('Potatoes, cabbages, pumpkins! Everything grows well under Doom. It wouldn\'t dare not to.', 'תפוחי אדמה, כרובים, דלעות! הכול גדל טוב תחת דום. זה לא היה מעז שלא.'),
     ('Vegetables for the cold! Buy a basket, and the basket too, if you like.', 'ירקות לקור! תקנה סל, ואת הסל עצמו גם, אם תרצה.')],
    [('Cheese, mutton, cookies, honey! A little of everything, and everything a little expensive.', 'גבינה, כבש, עוגיות, דבש! קצת מהכול, והכול קצת יקר.'),
     ('Welcome to my stall, stranger. Prices are fair. Doom set them. So they\'re fair.', 'ברוך הבא לדוכן שלי, זר. המחירים הוגנים. דום קבע אותם. אז הם הוגנים.')],
]
for i, pairs in enumerate(VGREET):
    lines('npc.enhanced.latverian_vendor.p%d' % i, pairs)
lines('npc.enhanced.latverian_vendor.business', [
    ('Business is excellent! Doom takes only half. The other half he lets me keep. Generous!',
     'העסקים מצוינים! דום לוקח רק חצי. את החצי השני הוא נותן לי להשאיר. נדיב!'),
    ('Very good, very good. Last month a witch bought every apple I had. With a goat\'s voice. I didn\'t ask.',
     'טוב מאוד, טוב מאוד. בחודש שעבר מכשפה קנתה את כל התפוחים שלי. בקול של עז. לא שאלתי.'),
    ('The Doombots don\'t eat, sadly. Biggest customers in town, and they never buy a thing.',
     'הדומבוטים לא אוכלים, לצערי. הלקוחות הכי גדולים בעיר, והם אף פעם לא קונים כלום.'),
    ('People who took Doom\'s deal come every day for something he asked. Forty pumpkins, sixty eggs... I\'m getting rich!',
     'מי שלקח את העסקה של דום בא כל יום לקנות משהו שהוא ביקש. ארבעים דלעות, שישים ביצים... אני מתעשר!'),
    ('*quietly* Between us? Hard. *loudly* WONDERFUL! Thanks to Doom!',
     '*בשקט* בינינו? קשה. *בקול* נפלא! תודה לדום!'),
    ('I sell to everyone, even heroes. Heroes pay well. Usually right before they go up to the castle.',
     'אני מוכר לכולם, אפילו לגיבורים. גיבורים משלמים טוב. בדרך כלל ממש לפני שהם עולים לטירה.'),
])

# ---- the Doombots
lines('npc.enhanced.doombot.hello', [
    ('CITIZEN. MOVE ALONG. DOOM IS WATCHING.', 'אזרח. המשך ללכת. דום צופה.'),
    ('HALT. STATE YOUR LOYALTY. ...LOYALTY ACCEPTED. PROCEED.', 'עצור. הצהר על נאמנותך. ...הנאמנות התקבלה. המשך.'),
    ('THIS UNIT SERVES DOOM. ALL UNITS SERVE DOOM. YOU WILL ALSO SERVE DOOM.', 'יחידה זו משרתת את דום. כל היחידות משרתות את דום. גם אתה תשרת את דום.'),
    ('STRANGER DETECTED. SMILE LEVEL: INSUFFICIENT. PLEASE SMILE MORE.', 'זוהה זר. רמת חיוך: לא מספקת. נא לחייך יותר.'),
    ('DOOM DOES NOT FORGIVE. DOOM DOES NOT FORGET. DOOM DOES NOT LIKE LOITERING.', 'דום לא סולח. דום לא שוכח. דום לא אוהב שמסתובבים סתם.'),
    ('SCANNING... NO WEAPONS OF FANTASTIC ORIGIN. YOU MAY PASS.', 'סורק... לא נמצא נשק ממקור פנטסטי. אתה רשאי לעבור.'),
])
lines('npc.enhanced.doombot.guard', [
    ('THIS UNIT GUARDS LATVERIA. LATVERIA IS DOOM. THEREFORE THIS UNIT GUARDS DOOM.', 'יחידה זו שומרת על לטבריה. לטבריה היא דום. לכן יחידה זו שומרת על דום.'),
    ('THE GATE. THE SQUARE. THE THRONE. YOU ARE NOT AUTHORISED TO KNOW MORE.', 'השער. הכיכר. הכס. אינך מורשה לדעת יותר.'),
    ('AGAINST HEROES, THIEVES AND REED RICHARDS. MOSTLY REED RICHARDS.', 'נגד גיבורים, גנבים וריד ריצ\'רדס. בעיקר ריד ריצ\'רדס.'),
    ('QUESTION LOGGED. QUESTIONER LOGGED. HAVE A PLEASANT DAY.', 'השאלה נרשמה. השואל נרשם. המשך יום נעים.'),
])
put('npc.enhanced.doombot.manners', 'HOSTILITY DETECTED. DOOM HAS BEEN INFORMED.', 'זוהתה עוינות. דום עודכן.')


def main():
    bad = [(k, len(v[i])) for k, v in ENTRIES.items() if k.startswith('npc.enhanced.') and not k.startswith('npc.enhanced.option.')
           for i in (0, 1) if len(v[i]) > 140]
    if bad:
        print('too long:', bad)
        sys.exit(1)
    for i, lang in enumerate(('en_us', 'he_il')):
        with open(OUT % lang, 'w', encoding='utf8') as f:
            json.dump({k: v[i] for k, v in ENTRIES.items()}, f, ensure_ascii=False, indent=2)
            f.write('\n')
    print(len(ENTRIES), 'keys')


if __name__ == '__main__':
    main()
