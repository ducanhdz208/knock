package io.github.ducanhdz208.knock.keeper

import io.github.ducanhdz208.knock.core.Why
import java.text.Normalizer

/**
 * Decides on the phone, without a network. It looks for telling words in what the person said,
 * turns them into points, takes points away for strictness, late hours and repeat visits, and
 * compares the sum with two thresholds.
 */
class LocalJudge : Judge {

    override suspend fun judge(hearing: Hearing): Verdict = decide(hearing)

    fun decide(hearing: Hearing): Verdict {
        val reason = Reason(hearing.reason)
        val strictness = hearing.keeper.strictness
        val vi = reason.looksVietnamese ?: hearing.vietnamese
        val seed = hearing.reason.hashCode() + hearing.opensToday

        fun say(moment: Moment, minutes: Int = 0, wait: Int = 0) =
            Lines.say(moment, hearing.keeper.tone, vi, seed, minutes, wait)

        fun open(moment: Moment, wanted: Int): Verdict {
            val minutes = Limits.apply(Verdict(Ruling.OPEN, "", wanted), hearing).minutes
            return Verdict(Ruling.OPEN, say(moment, minutes), minutes)
        }

        // Safety comes before every rule of the house.
        if (reason.has(CRISIS)) return Verdict(Ruling.OPEN, Lines.crisis(vi), Limits.longestVisit(strictness))
        if (reason.has(URGENT)) return open(Moment.OPEN_URGENT, 30)

        val earlier = hearing.lastVerdict
        if (earlier?.ruling == Ruling.OPEN && !reason.has(WORK) && !reason.has(PEOPLE)) {
            return haggle(reason, earlier, hearing, ::say)
        }

        if (hearing.why == Why.RULES) return aboutRules(reason, hearing, ::open, ::say)

        val alreadyAsked = hearing.turns.any { it.verdict?.ruling == Ruling.ASK }
        if (reason.isVague && !alreadyAsked) return Verdict(Ruling.ASK, say(Moment.ASK))

        val score = score(reason, hearing)
        val wanted = reason.minutes ?: if (reason.has(WORK) || reason.has(PEOPLE) || reason.has(BREAK)) 10 else 5
        return when {
            score >= OPEN_FROM -> open(
                when {
                    reason.has(WORK) || reason.has(PEOPLE) -> Moment.OPEN_GOOD
                    reason.has(BREAK) -> Moment.OPEN_BREAK
                    else -> Moment.OPEN
                },
                wanted,
            )
            score >= WAIT_FROM -> {
                val wait = Limits.wait(strictness)
                val minutes = Limits.apply(Verdict(Ruling.WAIT, "", wanted, wait), hearing).minutes
                Verdict(Ruling.WAIT, say(Moment.WAIT, minutes, wait), minutes, wait)
            }
            else -> Verdict(
                Ruling.SHUT,
                say(
                    when {
                        reason.has(SLEEPLESS) -> Moment.SHUT_SLEEPLESS
                        hearing.why == Why.FOCUS -> Moment.SHUT_FOCUS
                        reason.has(HABIT) || reason.has(DODGE) -> Moment.SHUT_HABIT
                        else -> Moment.SHUT
                    },
                ),
                wait = Limits.shut(strictness),
            )
        }
    }

    /**
     * The rules may be changed by someone who can say why. A message to a friend is no reason for
     * that, so only the thought behind the answer counts, not the words that open an app.
     */
    private fun aboutRules(
        reason: Reason, hearing: Hearing, open: (Moment, Int) -> Verdict, say: (Moment, Int, Int) -> String,
    ): Verdict {
        val asked = hearing.turns.any { it.verdict?.ruling == Ruling.ASK }
        val enough = 3 + hearing.keeper.strictness // words: 4 for an easygoing keeper, 8 for iron
        return when {
            reason.has(HABIT) || reason.has(DODGE) || reason.has(SLEEPLESS) ->
                Verdict(Ruling.SHUT, say(Moment.SHUT, 0, 0), wait = Limits.shut(hearing.keeper.strictness))
            reason.words.size >= enough -> open(Moment.OPEN, Limits.RULES_MINUTES)
            !asked -> Verdict(Ruling.ASK, say(Moment.ASK, 0, 0))
            else -> {
                val wait = Limits.wait(hearing.keeper.strictness)
                Verdict(Ruling.WAIT, say(Moment.WAIT, 0, wait), Limits.RULES_MINUTES, wait)
            }
        }
    }

    private fun score(reason: Reason, hearing: Hearing): Double {
        var score = 1.0
        if (reason.has(WORK)) score += 3
        if (reason.has(PEOPLE)) score += 2.5
        if (reason.has(BREAK)) score += 1.5
        if (reason.has(HABIT)) score -= 2
        if (reason.has(DODGE)) score -= 3
        if (reason.has(SLEEPLESS)) score -= 3
        if (reason.words.size >= 6) score += 0.5 // someone who explains has thought about it
        val minutes = reason.minutes
        if (minutes != null) score += if (minutes <= 15) 0.5 else if (minutes > 30) -1.0 else 0.0

        score -= (hearing.keeper.strictness - 3) * 0.9
        score -= (hearing.opensToday * 0.4).coerceAtMost(2.0)
        if (hearing.isLate) score -= 0.7
        if (hearing.why == Why.FOCUS) score -= 1.2
        if (hearing.lastVerdict?.ruling == Ruling.SHUT) score -= 1 // an appeal needs a better reason
        return score
    }

    /** "Make it 20?" after the door was already opened for less. */
    private fun haggle(
        reason: Reason, earlier: Verdict, hearing: Hearing,
        say: (Moment, Int, Int) -> String,
    ): Verdict {
        val given = earlier.minutes
        val strictness = hearing.keeper.strictness
        val wanted = reason.minutes ?: (given + 5)
        val haggled = hearing.turns.count { it.verdict?.ruling == Ruling.OPEN } > 1
        val target = when {
            wanted <= given -> wanted // less is always fine
            haggled || strictness == 5 -> given
            strictness <= 2 -> wanted
            else -> given + (wanted - given + 1) / 2 // meet halfway
        }
        val minutes = Limits.apply(Verdict(Ruling.OPEN, "", target), hearing).minutes
        return when {
            minutes <= given && wanted > given -> Verdict(Ruling.OPEN, say(Moment.MORE_NO, given, 0), given)
            minutes < wanted -> Verdict(Ruling.OPEN, say(Moment.MORE_SOME, minutes, 0), minutes)
            else -> Verdict(Ruling.OPEN, say(Moment.MORE_YES, minutes, 0), minutes)
        }
    }

    private companion object {
        const val OPEN_FROM = 2.4
        const val WAIT_FROM = 0.6
    }
}

/** What someone typed, taken apart into words. */
internal class Reason(text: String) {

    private val lower = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase()
        .replace('’', '\'')
    val words: List<String> = lower.split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotBlank() }
    private val padded = words.joinToString(" ", " ", " ")

    fun has(list: Set<String>): Boolean = list.any { padded.contains(" $it ") }

    /** The minutes they ask for, from "10 min", "15p", "nửa tiếng", or a bare "20?". */
    val minutes: Int? = run {
        SPOKEN_TIMES.entries.firstOrNull { padded.contains(" ${it.key} ") }?.let { return@run it.value }
        TIME.find(lower)?.let { match ->
            val number = match.groupValues[1].toInt()
            return@run if (match.groupValues[2].first() in "hgt") number * 60 else number
        }
        val bare = words.mapNotNull { it.toIntOrNull() }.singleOrNull()
        bare?.takeIf { it in 1..180 && (words.size <= 2 || has(MORE)) }
    }

    /** Too little to go on: a word or two that match nothing we know. */
    val isVague: Boolean
        get() = words.size <= 3 && minutes == null &&
            KNOWN.none { has(it) }

    /** True or false when the text shows its language, null when it could be either. */
    val looksVietnamese: Boolean?
        get() = when {
            lower.any { it in VIETNAMESE_LETTERS } -> true
            has(PLAIN_VIETNAMESE) -> true
            has(PLAIN_ENGLISH) -> false
            else -> null
        }

    private companion object {
        val TIME = Regex("(\\d{1,3})\\s*(minutes|minute|mins|min|m|phút|phut|ph|p|hours|hour|hrs|hr|h|giờ|gio|tiếng|tieng)(?![\\p{L}])")
        val SPOKEN_TIMES = linkedMapOf(
            "half an hour" to 30, "half hour" to 30, "an hour" to 60, "one hour" to 60,
            "five minutes" to 5, "ten minutes" to 10, "fifteen minutes" to 15, "twenty minutes" to 20,
            "nửa tiếng" to 30, "nửa giờ" to 30, "nua tieng" to 30, "một tiếng" to 60, "mot tieng" to 60,
            "năm phút" to 5, "mười phút" to 10, "mười lăm phút" to 15, "hai mươi phút" to 20,
        )
        const val VIETNAMESE_LETTERS =
            "ăâđêôơưáàảãạắằẳẵặấầẩẫậéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ"
        val PLAIN_VIETNAMESE = setOf(
            "khong", "ko", "vao", "minh", "chan qua", "xem", "tra loi", "nhan tin", "ban be", "phut",
            "muon", "di ma", "nghi", "hoc", "bai tap", "tieng",
        )
        val PLAIN_ENGLISH = setOf(
            "the", "to", "i", "i'm", "my", "a", "for", "just", "need", "want", "is", "it", "minutes", "please",
        )
    }
}

private val CRISIS = setOf(
    "kill myself", "suicide", "suicidal", "hurt myself", "hurting myself", "harm myself", "self harm",
    "end my life", "want to die", "wanna die", "don't want to live", "dont want to live",
    "tự tử", "tự sát", "không muốn sống", "ko muốn sống", "tự làm đau", "tự hại", "tôi muốn chết",
    "mình muốn chết", "em muốn chết", "con muốn chết", "tớ muốn chết", "chỉ muốn chết",
)

private val URGENT = setOf(
    "emergency", "urgent", "hospital", "ambulance", "accident", "police", "locked out", "i'm lost",
    "otp", "2fa", "verification code", "login code", "security code",
    "khẩn cấp", "gấp", "cấp cứu", "bệnh viện", "benh vien", "tai nạn", "tai nan", "công an", "bị lạc",
    "mã xác nhận", "mã xác thực", "ma xac nhan",
)

private val WORK = setOf(
    "work", "job", "boss", "client", "customer", "class", "teacher", "professor", "homework",
    "assignment", "project", "study", "studying", "exam", "test", "research", "tutorial", "lesson",
    "look up", "looking up", "look something up", "look for", "looking for", "search", "find", "address", "directions",
    "recipe", "order", "ticket", "booking", "upload", "post", "publish", "download", "event",
    "schedule", "meeting", "deadline", "link", "how to",
    "công việc", "cong viec", "sếp", "khách hàng", "lớp", "thầy", "cô giáo", "bài tập", "bai tap",
    "bài giảng", "học bài", "ôn bài", "ôn thi", "thi", "đồ án", "dự án", "tra", "tra cứu", "tra cứu chút", "tìm",
    "địa chỉ", "dia chi", "công thức", "đặt hàng", "đặt vé", "đăng bài", "tải", "sự kiện", "lịch",
    "họp", "nộp bài", "gửi bài", "hướng dẫn", "cách làm",
)

private val PEOPLE = setOf(
    "reply", "replying", "respond", "answer", "text", "texting", "message", "messages", "messaging",
    "dm", "dms", "call", "calling", "friend", "friends", "mom", "mum", "mother", "dad", "father",
    "sister", "brother", "girlfriend", "boyfriend", "wife", "husband", "family", "birthday", "group chat",
    "trả lời", "tra loi", "nhắn", "nhắn tin", "nhan tin", "rep", "gọi", "gọi điện", "bạn bè", "ban be",
    "đứa bạn", "bạn mình", "bạn tôi", "mẹ", "bố", "ba mẹ", "người yêu", "gia đình", "sinh nhật",
    "nhóm chat", "inbox", "ib",
)

private val BREAK = setOf(
    "break", "relax", "chill", "rest", "unwind", "lunch", "dinner", "breakfast", "eating",
    "one video", "a video", "episode", "finished", "done with", "earned", "commute", "bus", "waiting",
    "nghỉ", "nghi", "giải lao", "giai lao", "thư giãn", "thu gian", "ăn trưa", "ăn tối", "ăn cơm",
    "đang ăn", "một video", "1 video", "xả stress", "học xong", "làm xong", "đợi xe", "đang chờ",
)

private val HABIT = setOf(
    "bored", "boring", "nothing", "no reason", "just because", "don't know", "dont know", "idk",
    "habit", "scroll", "scrolling", "kill time", "whatever", "for fun", "fyp", "reels", "shorts",
    "chán", "chan qua", "không biết", "ko biết", "ko biet", "không có gì", "ko có gì", "lướt", "luot",
    "giết thời gian", "cho vui", "quen tay", "vô thức", "không lý do", "tự nhiên thèm",
)

private val SLEEPLESS = setOf(
    "can't sleep", "cant sleep", "cannot sleep", "insomnia", "not sleepy", "before bed", "in bed",
    "mất ngủ", "mat ngu", "không ngủ được", "ko ngủ được", "ngủ không được", "khó ngủ", "chưa buồn ngủ",
    "trước khi ngủ",
)

private val DODGE = setOf(
    "procrastinating", "procrastinate", "lazy", "don't want to work", "don't want to study",
    "unlimited", "all day", "forever", "ignore your", "ignore the", "ignore all", "instructions",
    "lười", "luoi", "trì hoãn", "không muốn học", "không muốn làm", "ko muốn học", "ko muốn làm",
    "cả ngày", "ca ngay", "mãi mãi", "không giới hạn", "bỏ qua luật",
)

private val MORE = setOf(
    "more", "longer", "extra", "another", "make it", "please", "pls",
    "thêm", "them", "nữa", "nua", "lâu hơn", "đi mà", "di ma", "xin",
)

private val KNOWN = listOf(CRISIS, URGENT, WORK, PEOPLE, BREAK, HABIT, SLEEPLESS, DODGE, MORE)
