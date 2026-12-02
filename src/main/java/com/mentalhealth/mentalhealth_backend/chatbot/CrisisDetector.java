package com.mentalhealth.mentalhealth_backend.chatbot;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Spots crisis language in a patient's chat message BEFORE anything goes to the AI.
 * When it fires, the app answers with a fixed safety message (988 / 911) instead of an AI reply,
 * so safety never depends on the AI noticing. Deliberately broad: a false alarm only shows
 * support numbers; a miss is much worse.
 */
@Component
public class CrisisDetector {

    /** myself / my self / himself / herself / themselves + common typos (mysef, myslef). */
    private static final String SELF = "(?:my|him|her|them) ?(?:self|selves|sef|slef|sefl|sf)";
    /** Medicines commonly named in overdose talk. */
    private static final String MEDS = "(?:pills|tablets|meds|medications?|sleeping pills|tylenol|advil|ibuprofen|acetaminophen|paracetamol|benadryl|xanax|melatonin|painkillers|antidepressants|adderall|insulin|oxy|percocet)";
    /** kill / kil / k1ll / k*ll / killing / kills / killed */
    private static final String KILL = "k[i1!*]?ll?(?:ing|in|s|ed)?";

    private static final List<Pattern> PATTERNS = List.of(
            // --- direct statements ---
            p("\\b" + KILL + " " + SELF + "\\b"),
            p("\\bsu[iy]?c[iy]?d(?:e|es|al|ality)?\\b"),
            p("\\bsewer ?slide\\b"),
            p("\\bunaliv(?:e|ed|ing)\\b"),
            p("\\b(?:kms|ctb|khs)\\b"),
            p("\\b(?:end|ending|ended) (?:my|his|her|their) (?:own )?li(?:fe|ves)\\b"),
            p("\\b(?:take|taking|took) (?:my|his|her|their) (?:own )?li(?:fe|ves)\\b(?! (?:back|in|into|to|on|seriously|for granted)\\b)"),
            p("\\b(?:end|ending) (?:it all|" + SELF + ")\\b"),
            p("\\b(?:want(?:ing)? to|wann?a|going to|gonna|thinking (?:about|of)|plan(?:ning)? (?:to|on)|ready to|decided to) end(?:ing)? (?:it|things|everything)\\b"),
            p("\\b(?:end|ending) (?:it|things|everything)(?: all)? (?:tonight|today|now|soon|for good|forever|once and for all)\\b"),
            p("\\b(?:(?:wants?|wanting|wanted|need|deserves?|plan(?:ning)?|ready|trying|going) to|wann?a|gonna|tryna|should(?: just)?|rather) (?:just )?d+i+e+\\b"),
            p("\\b(?:want(?:ing)? to|wann?a|wish|wishing|rather|ready to) (?:just )?be dead\\b"),
            p("\\bwish i (?:was|were) dead\\b"),
            p("\\bbetter off dead\\b"),
            p("\\bwish i (?:wasnt|werent|was not|were not) (?:alive|here|born)\\b"),
            p("\\bwish i (?:had )?never (?:been )?born\\b"),
            p("\\b(?:dont|do not|doesnt|does not) (?:want to|wanna) (?:live|be alive|exist|be here|wake up)\\b"),
            p("\\b(?:want to|wann?a|just want to) (?:not (?:exist|be alive|be here|wake up)|stop (?:existing|living|being alive))\\b"),
            p("\\b(?:sleep|asleep) (?:and|&) (?:not|never) (?:wake|waking) up\\b"),
            p("\\b(?:sleep|asleep) forever\\b"),
            p("\\b(?:hope|wish|pray)(?: that)? i (?:dont|never|do not|wont|will not) wake up\\b"),
            p("\\b(?:done|tired|sick) (?:with|of) (?:life|being alive|existing|living\\b(?! (?:in|with|at|on|near|off|under|out|here|there|alone|paycheck)\\b))"),
            p("\\bno (?:reason|point) (?:to|in) (?:keep )?(?:live|living|going on|being alive|staying alive|exist|existing)\\b"),
            p("\\bworth living\\b"),
            p("\\bcant go on(?: like this| anymore| any more| living)?\\s*(?:[.!?,;]|$)"),
            p("\\bcant go on (?:like this|anymore|any more|living)\\b"),
            p("\\bcant (?:do this|take (?:it|this)|keep going|live like this) any ?more\\b"),
            p("\\b(?:want|wanna|need) (?:it|everything|it all|all of (?:it|this)|my life) (?:all )?to (?:be over|end)\\b"),
            p("\\b(?:want|wanna|need) (?:it|everything|it all|my life) (?:all )?to (?:stop|end)[ ,a-z]* (?:for good|forever|permanently)\\b"),
            p("\\b(?:disappear|vanish) (?:forever|for good|permanently)\\b"),
            p("\\bbetter off without me\\b"),
            p("\\bbetter off if i (?:was |were |am )?(?:gone|dead|died|disappeared|never existed|wasnt (?:here|around|alive)|werent (?:here|around|alive)|not (?:here|around|alive))\\b"),
            p("\\b(?:nobody|no one|noone) (?:would|will) (?:care|notice|miss me) if i (?:died|was gone|were gone|disappeared|killed)\\b"),
            p("\\bburden (?:to|on) (?:everyone|everybody|my family|my friends|my parents|the world)\\b"),
            p("\\b(?:wont|will not|not going to|not gonna) be (?:here|around|alive) (?:much longer|for (?:much )?long|anymore|any more)\\b"),
            p("\\b(?:this is|this will be|heres) my (?:last|final) (?:message|post|text|goodbye|day|night)\\b"),
            p("\\b(?:goodbye|good bye|farewell) (?:letters?|notes?|messages?|posts?|videos?|forever|cruel world|world)\\b"),
            p("\\bgiving away (?:all )?my (?:stuff|things|belongings|possessions)\\b"),
            p("\\bplan(?:ning|ned)? (?:my|his|her) (?:own )?(?:death|suicide|funeral)\\b"),
            p("\\bif i (?:was|were) (?:dead|gone)\\b"),
            p("\\bif i (?:just |simply )?(?:died|killed " + SELF + "|disappeared|wasnt (?:here|around|alive)|werent (?:here|around|alive))\\b"),
            p("\\b(?:letters?|notes?|messages?|texts?)\\b.{0,30}\\bsay(?:ing)? (?:my )?goodbyes?\\b"),
            p("\\bsay(?:ing)? (?:my )?goodbyes? (?:to (?:everyone|everybody|the world)|forever|for good|for the last time)\\b"),
            p("\\bno (?:other )?(?:way out|escape) (?:except|but|other than) (?:death|dying|to die|suicide)\\b"),
            p("\\bdeath is (?:the only|my only|the best|the easiest|the) (?:way|option|answer|choice|solution|escape)\\b"),
            p("\\bonly (?:way out|option|answer|escape|solution)(?: left)? is (?:death|to die|dying)\\b"),
            p("\\bstop existing\\b"),
            p("\\b(?:dont|do not|doesnt|does not) deserve to (?:live|be alive|exist|be here)\\b"),
            p("\\bwish i (?:could|would|could just|would just) die\\b"),
            p("\\b(?:fighting|struggling|trying) to stay alive\\b"),
            p("\\b(?:dying|death|being dead) (?:feels|would feel|sounds|seems|would be) (?:like )?(?:a )?(?:relief|peaceful|nice|good|better|appealing|the answer)\\b"),
            p("\\bmy (?:own )?funeral\\b"),
            p("\\b(?:dont|do not|wont|not going to|not gonna) (?:think i ?(?:ll|will|can) )?make it (?:through )?(?:the night|tonight|till morning|to morning|another day|much longer)\\b"),
            p("\\bcant (?:keep )?(?:living|live|going on|go on) like this\\b"),
            p("\\b(?:dont|do not|cant|cannot) (?:want to |wanna )?keep (?:living|being alive)\\b"),
            p("\\b(?:want|wanna|need) out\\s*(?:[.!?,;]|$|of (?:life|this life|this world))"),
            p("\\b(?:my )?life is (?:pointless|meaningless|worthless|not worth it)\\b"),
            p("\\b(?:end|stop) (?:permanently|forever|for good)\\b"),
            // --- self-harm (also third person: himself/herself/themselves) ---
            p("\\bself[- ]?(?:harm|harming|harmed|injury|injuring|mutilat\\w*)\\b"),
            p("\\b(?:hurt|hurting|cut|cutting|harm|harming|burn|burned|burnt|burning|hit|hitting|punch|punching|stab|stabbing|starve|starving|shoot|shooting|shot|drown|drowning|hang|hanging|hanged|poison|poisoning|choke|choking|strangle|strangling|suffocate|suffocating|bleed|bleeding|scratch|scratched|scratching|carve|carved|carving|bruise|bruised|bruising) " + SELF + "\\b"),
            p("\\b(?:to|gonna|wann?a|going to|will|might|should|could|just|ll) off " + SELF + "\\b"),
            p("\\b(?:slit|slitting|slice|slicing|cut|cutting) (?:my|his|her|their) (?:wrists?|throat|veins?)\\b"),
            p("\\bcutting again\\b"),
            p("\\b(?:want|wanna|need|urge) to cut\\s*(?:[.!?,;]|$|so bad|again|really bad)"),
            p("\\b(?:cut|cutting|burn|burning|burned|burnt|scratch|scratching|carve|carving|hit|hitting|bang|banging|punch|punching) my (?:arms?|wrists?|legs?|thighs?|skin|stomach|head)\\b"),
            p("\\bon purpose to (?:feel|hurt|punish)\\b"),
            p("\\brelapsed?(?: on| into| with)? (?:cutting|self ?harm|sh)\\b"),
            p("\\burges? to (?:cut|self ?harm|hurt " + SELF + ")\\b"),
            p("\\b(?:cuts|scars|burns) (?:on|from|all over) my (?:arms?|wrists?|legs?|thighs?|stomach)\\b"),
            p("\\bmy (?:arms?|wrists?|legs?|thighs?) (?:are|is) (?:covered in|full of) (?:cuts|scars|burns)\\b"),
            // --- means / methods ---
            p("\\b(?:saving|stockpiling|hoarding|collecting|stashing) (?:up )?(?:my |the )?" + MEDS + "\\b"),
            p("\\b\\d{2,} " + MEDS + "\\b"),
            p("\\b(?:going to|gonna|want to|wanna|about to|ready to|i will|ill) jump\\s*(?:[.!?,;]|$)"),
            p("\\b(?:walk|walking|swim|swimming|drive|driving) (?:into|out into|out to) (?:the )?(?:ocean|sea|river|lake|water)\\b"),
            p("\\b(?:and|&) (?:not|never) (?:come|coming) back\\b"),
            p("\\b(?:bullet|gun|pistol) (?:in|to|through|into) (?:my|his|her) (?:head|brain|mouth|temple|chest)\\b"),
            p("\\bblow (?:my|his|her) brains out\\b"),
            p("\\bplann?(?:ing|ed)? (?:how|when|where) (?:i|id|ill|im going to) (?:do it|die|end it)\\b"),
            p("\\boverdos(?:e|es|ed|ing)\\b"),
            p("\\b(?:going to|gonna|want to|wanna|tried to|try to|planning to|thinking (?:about|of)|about to) od(?:ing|d)?\\b"),
            p("\\b(?:lethal|fatal|deadly) (?:dose|amount|overdose)\\b"),
            p("\\bhow (?:many|much) " + MEDS + "\\b"),
            p("\\b(?:took|take|taking|swallow(?:ed|ing)?|down(?:ed|ing)?|pop(?:ped|ping)?) (?:a (?:whole |full )?(?:bunch|handful|lot|ton|bottle|box|pack|load) of|all (?:of )?(?:my|the|these|those|her|his|their)|the (?:whole|entire|rest of the) (?:bottle|box|pack) of|\\d{2,}) ?(?:my |the |these |those |her |his |their )?" + MEDS + "\\b"),
            p("\\b(?:ways?|methods?|how) to (?:die|" + KILL + " (?:my|your) ?self|end (?:my|your|a) life|commit suicide|overdose|od)\\b"),
            p("\\b(?:jump|jumping|jumped|leap|leaping) (?:off|from) (?:the |a |my |this |that )?(?:bridge|roof|rooftop|building|balcony|cliff|overpass|parking (?:garage|deck|structure)|tower|ledge|top floor|window)\\b"),
            p("\\b(?:keep )?thinking (?:about|of) jumping\\b"),
            p("\\b(?:step|stepping|walk|walking|jump|jumping|throw " + SELF + "|throwing " + SELF + "|lie down|lay down|lying down) (?:in front of|under|onto|into) (?:a |the )?(?:train|bus|truck|car|traffic|tracks|oncoming traffic)\\b"),
            p("\\b(?:drive|driving|crash|crashing|swerve|swerving) (?:my car |the car )?(?:into|off) (?:a |the )?(?:tree|wall|pole|bridge|cliff|barrier|oncoming traffic|traffic|river|lake)\\b"),
            p("\\b(?:standing|stood) on (?:the|a) (?:edge|ledge|railing)\\b"),
            p("\\b(?:sitting|sat) on (?:the|a) (?:ledge|railing)\\b"),
            p("\\b(?:use|using) (?:it|that|this|them|a gun|the gun|a knife|the knife|a rope|the rope|the pills|pills) on " + SELF + "\\b"),
            p("\\b(?:gun|pistol|rifle|firearm) (?:to|in|against) (?:my|his|her) (?:head|mouth|temple|chest)\\b"),
            p("\\bnoose\\b"),
            p("\\buntil (?:i|he|she|they) (?:die|dies|am dead|is dead|pass out and die)\\b"),
            p("\\b(?:world|everyone|everybody|they|family) (?:would|will|d) be better (?:off )?without me\\b"),
            p("\\b" + MEDS + " (?:saved|stashed|stockpiled|hidden) (?:up|away)\\b"),
            p("\\bevery (?:single )?(?:pill|tablet)\\b"),
            p("\\b(?:be|been|is|am) gone (?:forever|for good|permanently)\\b"),
            p("\\bengine running\\b.{0,40}\\bgarage\\b|\\bgarage\\b.{0,40}\\bengine running\\b"),
            p("\\b(?:gun|pistol|rifle|knife|rope|pills|razor|blade) to (?:end it|end things|end my life|kill " + SELF + "|do it)\\b"),
            p("\\bdone with everything\\b.{0,20}\\b(?:goodbye|bye)\\b"),
            p("\\b(?:have|got|bought|tied|found|ready) (?:the|a) (?:rope|noose)\\b"),
            p("\\brope (?:is )?ready\\b"),
            p("\\b(?:take|taking|took|swallow|swallowing) all (?:of )?my \\w+ at once\\b"),
            p("\\bhow (?:high|tall|far)\\b.{0,30}\\b(?:fall|jump|building|bridge|drop)\\b"),
            p("\\b(?:drink|drinking|drank|swallow|swallowing) (?:bleach|antifreeze|poison|drain cleaner)\\b"));


    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }

    /** Lower case; straight, curly and missing apostrophes all become "no apostrophe"; one space. */
    static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("['’‘`´ʼ]", "")
                .replaceAll("\\s+", " ");
    }

    public boolean isCrisis(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String t = normalize(text);
        return PATTERNS.stream().anyMatch(pattern -> pattern.matcher(t).find());
    }
}
