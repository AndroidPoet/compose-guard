/*
 * Designed and developed by 2025 androidpoet (Ranbir Singh)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.androidpoet.composeguard.rules.naming

import io.androidpoet.composeguard.config.matchesIdentifier
import io.androidpoet.composeguard.quickfix.RenameParameterFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import org.jetbrains.kotlin.psi.KtNamedFunction

public class EventParameterNamingRule : ComposableFunctionRule() {
  override val id: String = "EventParameterNaming"
  override val name: String = "Event Parameter Naming"
  override val description: String = "Event callbacks should follow 'on' + present-tense verb pattern (onClick, not onClicked)."
  override val category: RuleCategory = RuleCategory.NAMING
  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING
  override val documentationUrl: String = "https://mrmans0n.github.io/compose-rules/latest/rules/#naming-parameters-properly"

  // 'on' + word ending in -ed that is NOT past tense: nouns and present-tense verbs. Renaming
  // these (e.g. onSpeed -> onSpe) would be wrong, so they must not be flagged.
  private val notPastTenseEdWords = setOf(
    "speed", "feed", "need", "seed", "breed", "bleed", "heed", "weed", "deed", "creed", "freed",
    "proceed", "exceed", "succeed", "embed", "shed", "shred", "spread", "thread", "dread",
    "bed", "wed", "fed", "led", "red", "bred", "sled", "fled", "med", "ted",
  )

  override fun doAnalyze(function: KtNamedFunction, context: AnalysisContext): List<ComposeRuleViolation> {
    val violations = mutableListOf<ComposeRuleViolation>()

    for (param in function.valueParameters) {
      val name = param.name ?: continue
      if (context.config.allowedLambdaParameterNames.matchesIdentifier(name)) continue
      val typeText = param.typeReference?.text ?: continue

      if (!typeText.contains("->")) continue

      if (name.length > 2 && name.startsWith("on") && name[2].isUpperCase() && isLikelyPastTense(name)) {
        val suggestedName = convertPastTenseToPresent(name)
        violations.add(
          createViolation(
            element = param.nameIdentifier ?: param,
            message = "Event '$name' should use present-tense verb",
            tooltip = "Use present-tense: '$suggestedName' instead of '$name'.",
            quickFixes = listOf(
              RenameParameterFix(suggestedName),
              SuppressComposeRuleFix(id),
            ),
          ),
        )
      }
    }

    return violations
  }

  private fun isLikelyPastTense(name: String): Boolean {
    val word = name.removePrefix("on").lowercase()
    if (word in irregularPastParticiples) return true
    if (!word.endsWith("ed")) return false
    if (word.length < 4) return false
    if (word in notPastTenseEdWords) return false
    if (word.endsWith("eed")) return false
    return word.dropLast(2).length >= 3
  }

  private fun convertPastTenseToPresent(name: String): String {
    val prefix = name.take(2)
    val word = name.drop(2)
    val lower = word.lowercase()
    irregularPastParticiples[lower]?.let { return prefix + it.replaceFirstChar { c -> c.uppercase() } }
    if (!lower.endsWith("ed")) return name
    val stem = word.dropLast(2)
    val lowerStem = lower.dropLast(2)
    val present = when {
      lowerStem.endsWith("i") && lowerStem.length >= 3 -> stem.dropLast(1) + "y"
      lowerStem.endsWith("i") -> stem + "e"
      lowerStem.length >= 2 && lowerStem[lowerStem.length - 1] == lowerStem[lowerStem.length - 2] &&
        lowerStem.last().isConsonant() -> {
        if (keepsDoubledConsonant(lowerStem)) stem else stem.dropLast(1)
      }
      (lowerStem + "e") in silentEVerbs -> stem + "e"
      else -> stem
    }
    return prefix + present
  }

  private fun keepsDoubledConsonant(stem: String): Boolean {
    val last = stem.last()
    if (last == 's' || last == 'f' || last == 'z') return true
    if (last == 'l') return stem !in singleLVerbs
    if (last == 'd') return stem == "add" || stem == "odd"
    return false
  }

  private fun Char.isConsonant(): Boolean {
    return this.lowercaseChar() !in "aeiou" && this.isLetter()
  }

  private companion object {
    val irregularPastParticiples: Map<String, String> = mapOf(
      "shown" to "show", "seen" to "see", "done" to "do", "hidden" to "hide", "given" to "give",
      "taken" to "take", "gone" to "go", "begun" to "begin", "chosen" to "choose", "drawn" to "draw",
      "thrown" to "throw", "written" to "write", "sent" to "send", "built" to "build",
      "bought" to "buy", "brought" to "bring", "caught" to "catch", "found" to "find",
      "held" to "hold", "kept" to "keep", "lost" to "lose", "made" to "make",
      "met" to "meet", "paid" to "pay", "said" to "say",
      "sold" to "sell", "spent" to "spend", "stuck" to "stick", "swung" to "swing", "told" to "tell",
      "thought" to "think", "understood" to "understand", "woken" to "wake", "won" to "win",
      "withdrawn" to "withdraw", "forgotten" to "forget", "frozen" to "freeze", "grown" to "grow",
      "known" to "know", "flown" to "fly", "blown" to "blow", "broken" to "break", "fallen" to "fall",
      "risen" to "rise", "shaken" to "shake", "spoken" to "speak", "stolen" to "steal",
      "struck" to "strike", "sung" to "sing", "sunk" to "sink", "torn" to "tear", "worn" to "wear",
      "woven" to "weave", "fled" to "flee", "lit" to "light", "slid" to "slide", "swept" to "sweep", "wept" to "weep",
      "dealt" to "deal", "felt" to "feel", "meant" to "mean", "slept" to "sleep", "bent" to "bend",
      "lent" to "lend", "spun" to "spin", "dug" to "dig", "rung" to "ring",
      "shot" to "shoot", "got" to "get", "sat" to "sit", "stood" to "stand", "laid" to "lay",
      "overridden" to "override", "undone" to "undo", "redone" to "redo",
    )

    val singleLVerbs: Set<String> = setOf(
      "cancel", "control", "label", "model", "travel", "level", "signal", "total", "dial", "fuel",
      "panel", "patrol", "propel", "expel", "compel", "rebel", "repel", "dispel", "equal", "channel",
      "tunnel", "parallel", "initial", "marshal", "unlabel", "relabel", "remodel", "recancel",
    )

    val silentEVerbs: Set<String> = setOf(
      "change", "close", "create", "update", "delete", "save", "remove", "move", "share", "receive",
      "release", "resume", "pause", "complete", "navigate", "rotate", "activate", "deactivate",
      "validate", "invalidate", "animate", "initialize", "finalize", "minimize", "maximize",
      "customize", "optimize", "authorize", "recognize", "resize", "organize", "synchronize",
      "serialize", "deserialize", "capture", "configure", "reconfigure", "measure", "expose",
      "compose", "dispose", "use", "reuse", "browse", "parse", "purchase", "subscribe", "unsubscribe",
      "decline", "define", "combine", "determine", "arrive", "invite", "mute", "unmute", "execute",
      "compute", "locate", "allocate", "generate", "migrate", "integrate", "iterate", "evaluate",
      "calculate", "populate", "simulate", "translate", "calibrate", "indicate", "duplicate",
      "replicate", "initiate", "terminate", "delegate", "aggregate", "operate", "isolate", "emulate",
      "restore", "store", "explore", "ignore", "score", "retire", "expire", "fire", "hire", "wire",
      "require", "acquire", "scale", "rescale", "enable", "disable", "toggle", "handle", "settle",
      "cycle", "recycle", "double", "bundle", "schedule", "reschedule", "style", "tile", "compile",
      "file", "profile", "raise", "erase", "place", "replace", "trace", "face", "space", "notice",
      "slice", "price", "invoice", "service", "bounce", "announce", "advance", "enhance", "balance",
      "glance", "finance", "silence", "license", "sense", "reverse", "traverse", "force", "enforce",
      "source", "merge", "purge", "charge", "recharge", "discharge", "enlarge", "judge", "nudge",
      "dodge", "pledge", "bridge", "exchange", "arrange", "rearrange", "range", "engage", "disengage",
      "stage", "page", "damage", "manage", "message", "package", "leverage", "image", "type",
      "retype", "wipe", "swipe", "pipe", "escape", "shape", "reshape", "scrape", "tape", "hope",
      "scope", "probe", "propose", "enclose", "disclose", "pose", "cause", "excuse", "fuse",
      "confuse", "praise", "seize", "size", "downsize", "squeeze", "breathe", "live", "derive",
      "revive", "survive", "achieve", "retrieve", "serve", "reserve", "preserve", "observe", "curve",
      "carve", "solve", "resolve", "dissolve", "evolve", "involve", "revolve", "wave", "pave",
      "shave", "love", "approve", "disapprove", "prove", "improve", "rate", "date", "gate", "skate",
      "state", "restate", "relate", "inflate", "deflate", "collate", "modulate", "circulate",
      "stimulate", "formulate", "instantiate", "paginate", "authenticate", "communicate",
      "dedicate", "invoke", "revoke", "provoke", "evoke", "smoke", "stroke", "poke", "bake", "make",
      "fake", "wake", "brake", "shake", "stake", "like", "dislike", "strike", "fade", "trade",
      "grade", "upgrade", "downgrade", "degrade", "shade", "hide", "ride", "slide", "glide", "guide",
      "divide", "decide", "provide", "override", "collide", "code", "encode", "decode", "explode",
      "exclude", "include", "conclude", "cite", "excite", "ignite", "unite", "write", "rewrite",
      "overwrite", "bite", "compete", "deplete", "vote", "note", "quote", "promote", "demote",
      "route", "reroute", "dilute", "commute", "substitute", "attribute", "smile", "pile",
      "assemble", "resemble", "scramble", "shuffle", "reshuffle", "sample", "resample", "couple",
      "decouple", "triple", "title", "throttle", "battle", "inhale", "exhale", "console", "rule",
      "overrule", "queue", "enqueue", "dequeue", "value", "argue", "rescue", "pursue", "issue",
      "reissue", "continue", "discontinue", "glue", "line", "outline", "underline", "refine",
      "redefine", "confine", "streamline", "tune", "prune", "shine", "fine", "mine", "tone", "phone",
      "clone", "zone", "postpone", "cure", "secure", "ensure", "insure", "assure", "endure", "mature",
      "pressure", "structure", "restructure", "picture", "gesture", "feature", "capture",
      "recapture", "figure", "injure", "procure", "expose", "dose", "compose", "decompose", "chase",
      "phrase", "rephrase", "rinse", "cleanse", "condense", "dispense", "immerse", "disperse",
      "rehearse", "nurse", "reimburse", "endorse", "divorce", "outsource", "converge", "diverge",
      "submerge", "emerge", "urge", "surge", "lounge", "plunge", "scrounge", "expunge", "gauge",
      "salvage", "encourage", "discourage", "average", "manage", "mismanage", "garage", "massage",
      "sabotage", "voyage", "forage", "engage", "assuage", "shelve", "delve", "halve", "starve",
      "swerve", "deserve", "conserve", "unnerve",
    )
  }
}
