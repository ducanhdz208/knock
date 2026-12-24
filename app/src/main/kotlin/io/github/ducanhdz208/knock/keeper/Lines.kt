package io.github.ducanhdz208.knock.keeper

import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.core.Tone.CHEEKY
import io.github.ducanhdz208.knock.core.Tone.DEADPAN
import io.github.ducanhdz208.knock.core.Tone.DIRECT
import io.github.ducanhdz208.knock.core.Tone.WARM
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.keeper.Moment.ASK
import io.github.ducanhdz208.knock.keeper.Moment.HELLO_FOCUS
import io.github.ducanhdz208.knock.keeper.Moment.HELLO_LIMIT
import io.github.ducanhdz208.knock.keeper.Moment.HELLO_NIGHT
import io.github.ducanhdz208.knock.keeper.Moment.HELLO_RULES
import io.github.ducanhdz208.knock.keeper.Moment.HELLO_VISIT
import io.github.ducanhdz208.knock.keeper.Moment.MORE_NO
import io.github.ducanhdz208.knock.keeper.Moment.MORE_SOME
import io.github.ducanhdz208.knock.keeper.Moment.MORE_YES
import io.github.ducanhdz208.knock.keeper.Moment.OPEN
import io.github.ducanhdz208.knock.keeper.Moment.OPEN_BREAK
import io.github.ducanhdz208.knock.keeper.Moment.OPEN_GOOD
import io.github.ducanhdz208.knock.keeper.Moment.OPEN_URGENT
import io.github.ducanhdz208.knock.keeper.Moment.SHUT
import io.github.ducanhdz208.knock.keeper.Moment.SHUT_FOCUS
import io.github.ducanhdz208.knock.keeper.Moment.SHUT_HABIT
import io.github.ducanhdz208.knock.keeper.Moment.SHUT_SLEEPLESS
import io.github.ducanhdz208.knock.keeper.Moment.TIME_UP
import io.github.ducanhdz208.knock.keeper.Moment.WAIT

/** The moments in which the keeper has something to say of its own. */
enum class Moment {
    HELLO_LIMIT, HELLO_VISIT, HELLO_FOCUS, HELLO_NIGHT, HELLO_RULES,
    TIME_UP,
    ASK,
    OPEN, OPEN_GOOD, OPEN_BREAK, OPEN_URGENT,
    WAIT,
    SHUT, SHUT_HABIT, SHUT_SLEEPLESS, SHUT_FOCUS,
    MORE_YES, MORE_SOME, MORE_NO,
}

/** The keeper's own lines. {min} is the length of the visit, {wait} the time to wait. */
object Lines {

    fun hello(why: Why, tone: Tone, vietnamese: Boolean, seed: Int): String {
        val moment = when (why) {
            Why.LIMIT -> HELLO_LIMIT
            Why.EVERY_VISIT -> HELLO_VISIT
            Why.FOCUS -> HELLO_FOCUS
            Why.NIGHT -> HELLO_NIGHT
            Why.RULES -> HELLO_RULES
        }
        return say(moment, tone, vietnamese, seed)
    }

    fun say(
        moment: Moment, tone: Tone, vietnamese: Boolean, seed: Int, minutes: Int = 0, wait: Int = 0,
    ): String {
        val lines = (if (vietnamese) VI else EN).getValue(tone).getValue(moment)
        val waitText = if (vietnamese) "$wait phút" else if (wait == 1) "1 minute" else "$wait minutes"
        return lines[seed.mod(lines.size)].replace("{min}", "$minutes").replace("{wait}", waitText)
    }

    /** Said in one voice, whatever the tone: nobody should get a joke here. */
    fun crisis(vietnamese: Boolean) = if (vietnamese) {
        "Chuyện này quan trọng hơn mọi giới hạn, nên cửa mở. Nếu bạn có thể làm đau bản thân, " +
            "hãy gọi cấp cứu ngay, hoặc gọi một người bạn tin tưởng. Bạn không phải chịu một mình."
    } else {
        "This matters more than any limit, so the door is open. If you might hurt yourself, call " +
            "your local emergency number now, or someone you trust. You don't have to carry this alone."
    }

    private val EN: Map<Tone, Map<Moment, List<String>>> = mapOf(
        WARM to mapOf(
            HELLO_LIMIT to listOf("That was today's time. What do you need in there?"),
            HELLO_VISIT to listOf("Hi. What brings you here?", "Good to see you. What's it for?"),
            HELLO_FOCUS to listOf("You're in the middle of a focus session. Is it important?"),
            HELLO_NIGHT to listOf("It's late, and you asked me to keep this shut. What's up?"),
            HELLO_RULES to listOf("You'd like to change the rules. What happened?"),
            TIME_UP to listOf("That's your time. Did you get it done?"),
            ASK to listOf(
                "Tell me a little more. What will you do in there?",
                "I'm listening. What exactly do you need?",
            ),
            OPEN to listOf("All right. {min} minutes, on purpose."),
            OPEN_GOOD to listOf(
                "That sounds worth it. {min} minutes.",
                "Of course, go take care of it. {min} minutes.",
            ),
            OPEN_BREAK to listOf("A break is fine. {min} minutes, enjoy them."),
            OPEN_URGENT to listOf("Go. {min} minutes, and more if you need it."),
            WAIT to listOf("Let's give it {wait}. If you still want it then, it's yours."),
            SHUT to listOf("Not this time. Do something you'll be glad about later."),
            SHUT_HABIT to listOf("I think your thumb knocked, not you. Let's leave it."),
            SHUT_SLEEPLESS to listOf("A bright screen won't help you sleep. Put the phone down and rest."),
            SHUT_FOCUS to listOf("You're doing well. Finish the session first."),
            MORE_YES to listOf("Okay, {min} minutes it is."),
            MORE_SOME to listOf("I can stretch to {min} minutes."),
            MORE_NO to listOf("That's as far as I go. {min} minutes still stand."),
        ),
        DIRECT to mapOf(
            HELLO_LIMIT to listOf("Today's time is used up. Why now?"),
            HELLO_VISIT to listOf("What for?", "Reason?"),
            HELLO_FOCUS to listOf("You're in focus. What can't wait?"),
            HELLO_NIGHT to listOf("It's night hours. What for?"),
            HELLO_RULES to listOf("Why change the rules?"),
            TIME_UP to listOf("Time's up. Done?"),
            ASK to listOf("Too vague. What exactly?", "Be specific."),
            OPEN to listOf("{min} minutes."),
            OPEN_GOOD to listOf("Good reason. {min} minutes.", "Fine. {min} minutes. Do that, then leave."),
            OPEN_BREAK to listOf("{min} minutes. Then back."),
            OPEN_URGENT to listOf("Go. {min} minutes."),
            WAIT to listOf("Wait {wait}. Then decide again."),
            SHUT to listOf("No. Come back later."),
            SHUT_HABIT to listOf("That's not a reason. No."),
            SHUT_SLEEPLESS to listOf("No. Screen off, eyes closed."),
            SHUT_FOCUS to listOf("Not during focus."),
            MORE_YES to listOf("{min} minutes. Done."),
            MORE_SOME to listOf("{min} minutes. Final."),
            MORE_NO to listOf("No. It stays at {min} minutes."),
        ),
        CHEEKY to mapOf(
            HELLO_LIMIT to listOf("You again! Today's time is gone. What's the story?"),
            HELLO_VISIT to listOf("Who's there? And more to the point, why?"),
            HELLO_FOCUS to listOf("Psst. You're supposed to be focusing. What is it?"),
            HELLO_NIGHT to listOf("Look at the clock. Now look at me. What's so urgent?"),
            HELLO_RULES to listOf("Oh, we're rewriting the rules now? Let's hear it."),
            TIME_UP to listOf("Ding! Time's up. Did you do the thing?"),
            ASK to listOf("Nice try. That could mean anything. To do what?"),
            OPEN to listOf("Fine, {min} minutes. I'm counting."),
            OPEN_GOOD to listOf("A real reason! I'm almost proud. {min} minutes."),
            OPEN_BREAK to listOf("Break granted. {min} minutes, and I can see the clock."),
            OPEN_URGENT to listOf("No jokes. Go. {min} minutes."),
            WAIT to listOf("Let's see if you still care in {wait}."),
            SHUT to listOf("Nope. The outside world says hi, by the way."),
            SHUT_HABIT to listOf("Bored? That's this app's favourite word. Not mine."),
            SHUT_SLEEPLESS to listOf("There are no sheep in there. Count them the old way."),
            SHUT_FOCUS to listOf("Lovely escape plan. Back to work, you."),
            MORE_YES to listOf("{min} minutes? You drive a hard bargain. Deal."),
            MORE_SOME to listOf("Meet me at {min} minutes."),
            MORE_NO to listOf("Haggling ends here. {min} minutes."),
        ),
        DEADPAN to mapOf(
            HELLO_LIMIT to listOf("The time is used up. And yet, here you are."),
            HELLO_VISIT to listOf("A visitor. How unexpected. Purpose?"),
            HELLO_FOCUS to listOf("This is an interesting way to focus."),
            HELLO_NIGHT to listOf("It is late. The app will still exist tomorrow."),
            HELLO_RULES to listOf("The rules were your idea. Go on."),
            TIME_UP to listOf("Time is up. As agreed."),
            ASK to listOf("That was a sentence. I was hoping for a reason."),
            OPEN to listOf("{min} minutes. Contain your excitement."),
            OPEN_GOOD to listOf("An actual reason. {min} minutes."),
            OPEN_BREAK to listOf("Rest, if you can call it that. {min} minutes."),
            OPEN_URGENT to listOf("Go. {min} minutes."),
            WAIT to listOf("Wait {wait}. The suspense will be bearable."),
            SHUT to listOf("No. Nothing in there has changed since last time."),
            SHUT_HABIT to listOf("Boredom is not an emergency."),
            SHUT_SLEEPLESS to listOf("Scrolling is a curious way to fall asleep. No."),
            SHUT_FOCUS to listOf("You set a timer. I intend to respect it."),
            MORE_YES to listOf("{min} minutes. How generous of me."),
            MORE_SOME to listOf("{min} minutes. My own kindness overwhelms me."),
            MORE_NO to listOf("It was {min} minutes. It is still {min} minutes."),
        ),
    )

    private val VI: Map<Tone, Map<Moment, List<String>>> = mapOf(
        WARM to mapOf(
            HELLO_LIMIT to listOf("Hôm nay bạn dùng hết giờ rồi. Bạn cần vào làm gì?"),
            HELLO_VISIT to listOf("Chào bạn. Bạn vào đây để làm gì nè?", "Gặp bạn vui ghê. Vào có việc gì đó?"),
            HELLO_FOCUS to listOf("Bạn đang trong phiên tập trung mà. Có việc gì quan trọng không?"),
            HELLO_NIGHT to listOf("Khuya rồi, bạn có dặn mình giữ cửa. Có chuyện gì vậy?"),
            HELLO_RULES to listOf("Bạn muốn đổi luật. Có chuyện gì vậy?"),
            TIME_UP to listOf("Hết giờ rồi nè. Bạn xong việc chưa?"),
            ASK to listOf(
                "Kể rõ hơn chút nha. Bạn sẽ làm gì trong đó?",
                "Mình nghe đây. Cụ thể là bạn cần gì?",
            ),
            OPEN to listOf("Ừ, {min} phút. Lần này là bạn chủ động nha."),
            OPEN_GOOD to listOf("Việc này đáng mà. {min} phút nha.", "Được chứ, vào lo việc đi. {min} phút."),
            OPEN_BREAK to listOf("Nghỉ chút cũng tốt. {min} phút nha."),
            OPEN_URGENT to listOf("Vào đi. {min} phút, cần thêm thì cứ nói."),
            WAIT to listOf("Đợi {wait} nha. Lúc đó vẫn muốn vào thì cửa mở."),
            SHUT to listOf("Lần này thôi nha. Làm gì đó mà lát nữa bạn thấy vui đi."),
            SHUT_HABIT to listOf("Hình như ngón tay gõ cửa, không phải bạn. Thôi nha."),
            SHUT_SLEEPLESS to listOf("Màn hình sáng không giúp bạn ngủ đâu. Bỏ máy xuống, nghỉ nha."),
            SHUT_FOCUS to listOf("Bạn đang làm tốt mà. Xong phiên này đã."),
            MORE_YES to listOf("Ừ, {min} phút nha."),
            MORE_SOME to listOf("Mình nới được tới {min} phút thôi."),
            MORE_NO to listOf("Hết mức rồi. Vẫn là {min} phút nha."),
        ),
        DIRECT to mapOf(
            HELLO_LIMIT to listOf("Hết giờ hôm nay rồi. Vào làm gì?"),
            HELLO_VISIT to listOf("Vào làm gì?", "Lý do?"),
            HELLO_FOCUS to listOf("Đang tập trung. Việc gì không đợi được?"),
            HELLO_NIGHT to listOf("Đang giờ đêm. Vào làm gì?"),
            HELLO_RULES to listOf("Sao lại đổi luật?"),
            TIME_UP to listOf("Hết giờ. Xong chưa?"),
            ASK to listOf("Chung chung quá. Cụ thể là gì?", "Nói rõ ra."),
            OPEN to listOf("{min} phút."),
            OPEN_GOOD to listOf("Lý do ổn. {min} phút.", "Được. {min} phút. Xong việc thì ra."),
            OPEN_BREAK to listOf("{min} phút. Rồi quay lại."),
            OPEN_URGENT to listOf("Vào đi. {min} phút."),
            WAIT to listOf("Đợi {wait}. Rồi tính tiếp."),
            SHUT to listOf("Không. Để sau."),
            SHUT_HABIT to listOf("Đó không phải lý do. Không."),
            SHUT_SLEEPLESS to listOf("Không. Tắt màn hình, nhắm mắt."),
            SHUT_FOCUS to listOf("Đang tập trung thì không."),
            MORE_YES to listOf("{min} phút. Chốt."),
            MORE_SOME to listOf("{min} phút. Hết."),
            MORE_NO to listOf("Không. Vẫn {min} phút."),
        ),
        CHEEKY to mapOf(
            HELLO_LIMIT to listOf("Lại là bạn! Hết giờ hôm nay rồi. Kể nghe coi."),
            HELLO_VISIT to listOf("Ai đó? Mà quan trọng hơn: vào chi vậy?"),
            HELLO_FOCUS to listOf("Ê, đang tập trung mà. Gì đó?"),
            HELLO_NIGHT to listOf("Nhìn đồng hồ đi. Rồi nhìn mình nè. Gấp vụ gì?"),
            HELLO_RULES to listOf("Ủa, giờ đòi sửa luật hả? Nói nghe thử."),
            TIME_UP to listOf("Reng! Hết giờ. Xong việc chưa đó?"),
            ASK to listOf("Khéo ghê. Nhưng cụ thể là làm gì?"),
            OPEN to listOf("Thôi được, {min} phút. Đang đếm nha."),
            OPEN_GOOD to listOf("Có lý do thật luôn! {min} phút nha."),
            OPEN_BREAK to listOf("Cho nghỉ. {min} phút, mình canh giờ đó."),
            OPEN_URGENT to listOf("Không đùa nữa. Vào đi, {min} phút."),
            WAIT to listOf("Để coi {wait} nữa bạn còn thèm không."),
            SHUT to listOf("Không nha. Thế giới ngoài kia gửi lời chào bạn."),
            SHUT_HABIT to listOf("Chán hả? App này khoái chữ đó lắm. Mình thì không."),
            SHUT_SLEEPLESS to listOf("Trong đó không có cừu đâu. Đếm kiểu cũ đi."),
            SHUT_FOCUS to listOf("Kế trốn hay đó. Quay lại làm tiếp đi."),
            MORE_YES to listOf("{min} phút? Trả giá giỏi ghê. Chốt."),
            MORE_SOME to listOf("Gặp nhau ở {min} phút nha."),
            MORE_NO to listOf("Hết trả giá. {min} phút thôi."),
        ),
        DEADPAN to mapOf(
            HELLO_LIMIT to listOf("Hết giờ rồi. Vậy mà bạn vẫn ở đây."),
            HELLO_VISIT to listOf("Có khách. Bất ngờ ghê. Mục đích?"),
            HELLO_FOCUS to listOf("Một cách tập trung khá lạ."),
            HELLO_NIGHT to listOf("Khuya rồi. Mai app này vẫn còn."),
            HELLO_RULES to listOf("Luật là do bạn đặt. Nói tiếp đi."),
            TIME_UP to listOf("Hết giờ. Như đã thoả thuận."),
            ASK to listOf("Đó là một câu. Mình đang chờ một lý do."),
            OPEN to listOf("{min} phút. Đừng phấn khích quá."),
            OPEN_GOOD to listOf("Một lý do thật sự. {min} phút."),
            OPEN_BREAK to listOf("Nghỉ ngơi, nếu gọi vậy được. {min} phút."),
            OPEN_URGENT to listOf("Vào đi. {min} phút."),
            WAIT to listOf("Đợi {wait}. Chắc là chịu được."),
            SHUT to listOf("Không. Trong đó vẫn y như lần trước."),
            SHUT_HABIT to listOf("Chán không phải chuyện khẩn cấp."),
            SHUT_SLEEPLESS to listOf("Lướt để ngủ là một ý tưởng lạ. Không."),
            SHUT_FOCUS to listOf("Bạn đặt giờ. Mình tôn trọng nó."),
            MORE_YES to listOf("{min} phút. Mình hào phóng thật."),
            MORE_SOME to listOf("{min} phút. Mình tự cảm động luôn."),
            MORE_NO to listOf("Đã là {min} phút. Vẫn là {min} phút."),
        ),
    )
}
