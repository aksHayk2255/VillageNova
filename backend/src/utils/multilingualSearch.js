const SUPPORTED_LANGUAGES = {
  en: { code: 'en', name: 'English', nativeName: 'English', bcp47: 'en-IN' },
  ml: { code: 'ml', name: 'Malayalam', nativeName: 'മലയാളം', bcp47: 'ml-IN' },
  hi: { code: 'hi', name: 'Hindi', nativeName: 'हिन्दी', bcp47: 'hi-IN' },
  ta: { code: 'ta', name: 'Tamil', nativeName: 'தமிழ்', bcp47: 'ta-IN' },
  kn: { code: 'kn', name: 'Kannada', nativeName: 'ಕನ್ನಡ', bcp47: 'kn-IN' },
  te: { code: 'te', name: 'Telugu', nativeName: 'తెలుగు', bcp47: 'te-IN' },
};

const SUPPORTED_LANGUAGE_CODES = Object.keys(SUPPORTED_LANGUAGES);

const REGIONAL_KEYWORD_ALIASES = [
  // Rice & Grains
  ['അരി', ['rice']],
  ['ചോറ്', ['rice']],
  ['chawal', ['rice']],
  ['चावल', ['rice']],
  ['அரிசி', ['rice']],
  ['ಅಕ್ಕಿ', ['rice']],
  ['బియ్యం', ['rice']],
  ['റാഗി', ['ragi', 'millet']],
  ['रागी', ['ragi', 'millet']],
  ['ragi', ['ragi', 'millet']],
  ['ധാന്യം', ['grains', 'millet']],
  ['അന്നം', ['grains']],
  ['anaj', ['grains']],
  ['अनाज', ['grains']],
  ['ഗോതമ്പ്', ['wheat']],
  ['gehu', ['wheat']],
  ['गेहूं', ['wheat']],
  // Honey
  ['തേൻ', ['honey']],
  ['തേന്', ['honey']],
  ['shahad', ['honey']],
  ['शहद', ['honey']],
  ['தேன்', ['honey']],
  ['ಜೇನು', ['honey']],
  ['తేనె', ['honey']],
  // Vegetables & Produce
  ['പച്ചക്കറി', ['vegetable', 'produce', 'fresh']],
  ['sabzi', ['vegetable', 'produce']],
  ['सब्जी', ['vegetable', 'produce']],
  ['കായ്കറി', ['vegetable']],
  ['காய்கறி', ['vegetable']],
  ['ತರಕಾರಿ', ['vegetable']],
  ['కూరగాయలు', ['vegetable']],
  // Handmade / Handicrafts / Handloom
  ['കരകൗശല', ['handmade', 'handicraft', 'craft']],
  ['കൈത്തറി', ['handloom', 'woven']],
  ['hastshilp', ['handmade', 'handicraft']],
  ['हस्तशिल्प', ['handmade', 'handicraft']],
  ['hathkargha', ['handloom']],
  ['கைத்தறி', ['handloom']],
  ['கைவினை', ['handmade', 'handicraft']],
  ['ಕರಕುಶಲ', ['handmade', 'handicraft']],
  ['హస్తకళ', ['handmade', 'handicraft']],
  ['handmade', ['handmade', 'handicraft', 'handloom', 'craft']],
  // Dairy & Ghee
  ['നെയ്യ്', ['ghee', 'dairy']],
  ['ghee', ['ghee', 'dairy']],
  ['घी', ['ghee', 'dairy']],
  ['പാൽ', ['milk', 'dairy']],
  ['doodh', ['milk', 'dairy']],
  ['दूध', ['milk', 'dairy']],
  // Spices / Oil / Homemade
  ['മഞ്ഞൾ', ['turmeric']],
  ['haldi', ['turmeric']],
  ['हल्दी', ['turmeric']],
  ['കുരുമുളക്', ['pepper', 'black pepper', 'spices']],
  ['ഏലം', ['cardamom', 'spices']],
  ['ഗ്രാമ്പൂ', ['cloves', 'spices']],
  ['സുഗന്ധവ്യഞ്ജനങ്ങൾ', ['spices', 'masala']],
  ['എണ്ണ', ['oil', 'coconut oil']],
  ['വെളിച്ചെണ്ണ', ['coconut oil', 'oil']],
  ['തേങ്ങ', ['coconut', 'copra']],
  ['tel', ['oil']],
  ['तेल', ['oil']],
  ['അച്ചാർ', ['pickle', 'homemade']],
  ['achaar', ['pickle', 'homemade']],
  // Kerala Rice, Banana, Vegetables, Fruits, Snacks, Textiles, Fish
  ['മട്ട', ['matta', 'rice']],
  ['ഞവര', ['njavara', 'rice']],
  ['നേന്ത്രക്കായ', ['nendran', 'banana']],
  ['ഏത്തക്കായ', ['nendran', 'banana']],
  ['ചിപ്സ്', ['banana chips', 'chips']],
  ['ചക്ക', ['jackfruit']],
  ['പഴങ്ങൾ', ['fruits']],
  ['കപ്പ', ['tapioca']],
  ['ചേന', ['elephant yam', 'yam']],
  ['പച്ചമുളക്', ['green chilli', 'chilli']],
  ['ഹൽവ', ['halwa', 'snacks']],
  ['ഉണ്ണിയപ്പം', ['unniyappam', 'snacks']],
  ['അച്ചപ്പം', ['achappam', 'snacks']],
  ['കുഴലപ്പം', ['kuzhalappam', 'snacks']],
  ['കസവ്', ['kasavu', 'saree']],
  ['മുണ്ട്', ['mundu', 'handloom']],
  ['കയർ', ['coir', 'handicrafts']],
  ['ഉണക്കമീൻ', ['dry fish', 'seafood']],
  ['മീൻ', ['fish', 'seafood']],
  // Barter
  ['കൈമാറ്റം', ['barter', 'exchange']],
  ['പകരം', ['barter', 'exchange']],
  ['badla', ['barter', 'exchange']],
  ['अदला बदली', ['barter', 'exchange']],
  ['பரிமாற்றம்', ['barter', 'exchange']],
  ['ವಿನಿಮಯ', ['barter', 'exchange']],
  ['మార్పిడి', ['barter', 'exchange']],
];

const NUMBER_WORDS = [
  ['നൂറ്', 100],
  ['നൂറു', 100],
  ['ഇരുനൂറ്', 200],
  ['മുന്നൂറ്', 300],
  ['അഞ്ഞൂറ്', 500],
  ['ആയിരം', 1000],
  ['सौ', 100],
  ['पांच सौ', 500],
  ['पाँच सौ', 500],
  ['sau', 100],
  ['panch sau', 500],
  ['நூறு', 100],
  ['ஐந்நூறு', 500],
  ['ನೂರು', 100],
  ['ಐನೂರು', 500],
  ['వంద', 100],
  ['ఐదు వందలు', 500],
];

const REGIONAL_UNDER_PATTERNS = [
  'താഴെ',
  'കുറവ്',
  'ke andar',
  'ke niche',
  'se kam',
  'कम',
  'अंदर',
  'கீழ்',
  'குறைவான',
  'ಕೆಳಗೆ',
  'ಒಳಗೆ',
  'లోపు',
  'తక్కువ',
];

function isValidLanguageCode(code) {
  return SUPPORTED_LANGUAGE_CODES.includes(String(code || '').trim().toLowerCase());
}

function normalizeLanguageCode(code, fallback = 'en') {
  const lower = String(code || '').trim().toLowerCase();
  if (SUPPORTED_LANGUAGE_CODES.includes(lower)) return lower;
  return fallback;
}

function normalizeRegionalQuery(rawQuery = '') {
  const originalQuery = String(rawQuery || '').trim();
  const lower = originalQuery.toLowerCase();

  const aliasTerms = new Set();
  for (const [token, mappedList] of REGIONAL_KEYWORD_ALIASES) {
    if (lower.includes(token.toLowerCase())) {
      mappedList.forEach((m) => aliasTerms.add(m));
    }
  }

  let inferredMaxPrice = null;
  const digitMatch = lower.match(
    /(?:under|below|less\s+than|max|up\s*to|<=?|ke\s+andar|ke\s+niche|se\s+kam)\s*(?:₹|rs\.?|inr|rupaye|rupees)?\s*(\d+(?:\.\d+)?)/i
  );
  if (digitMatch) {
    inferredMaxPrice = Number(digitMatch[1]);
  } else {
    const numBeforePhrase = lower.match(
      /(\d+(?:\.\d+)?)\s*(?:₹|rs\.?|inr|rupaye|rupees)?\s*(?:ke\s+andar|ke\s+niche|se\s+kam|രൂപയ്ക്ക്\s+താഴെ|രൂപയിൽ\s+താഴെ|கீழ்|ಕೆಳಗೆ|లోపు)/i
    );
    if (numBeforePhrase) {
      inferredMaxPrice = Number(numBeforePhrase[1]);
    } else {
      const hasUnderHint = REGIONAL_UNDER_PATTERNS.some((p) => lower.includes(p.toLowerCase()));
      if (hasUnderHint) {
        for (const [word, num] of NUMBER_WORDS) {
          if (lower.includes(word.toLowerCase())) {
            inferredMaxPrice = num;
            break;
          }
        }
      }
    }
  }

  const barterIntent =
    aliasTerms.has('barter') || /\b(barter|exchange|swap|trade)\b/i.test(lower);

  return {
    originalQuery,
    canonicalTerms: Array.from(aliasTerms),
    maxPrice: inferredMaxPrice,
    barterIntent,
    detectedRegionalTerms: aliasTerms.size > 0,
  };
}

module.exports = {
  SUPPORTED_LANGUAGES,
  SUPPORTED_LANGUAGE_CODES,
  isValidLanguageCode,
  normalizeLanguageCode,
  normalizeRegionalQuery,
};
