package org.ymyu.thirtySecondsMC.game

import org.ymyu.thirtySecondsMC.model.CharacterState
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.Status
import java.util.Locale

fun interface ConditionContext {
    fun variable(name: String): Any?
    fun call(name: String, args: List<Any?>): Any? = false
}

fun interface ConditionCompiled {
    fun test(ctx: ConditionContext): Boolean
}

/**
 * 事件、结局、彩蛋共用的布尔条件表达式语言。
 * 例：`day >= 5 and all_alive`、`has("radio") and flag("army_signal")`、
 * `status("son", "mutant")`；中文的 且/或/≥/≤ 会自动规范化。
 */
object ConditionParser {
    fun compile(expression: String?): ConditionCompiled {
        val normalized = normalize(expression?.takeIf { it.isNotBlank() } ?: "false")
        val parser = Parser(Lexer(normalized).tokens())
        val node = parser.parseExpression()
        parser.expectEnd()
        return ConditionCompiled { ctx -> truthy(node.eval(ctx)) }
    }

    private fun normalize(input: String): String {
        val s = input.replace("≥", ">=").replace("≤", "<=").replace("≠", "!=")
            .replace("且", " and ").replace("或", " or ").replace("！", " not ")
        val out = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (c == '=') {
                val prev = i > 0 && s[i - 1] in "><!="
                val next = i + 1 < s.length && s[i + 1] == '='
                if (!prev && !next) { out.append("=="); continue }
            }
            out.append(c)
        }
        return out.toString()
    }

    fun truthy(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        else -> value.toString().isNotEmpty()
    }

    private fun number(value: Any?): Double = when (value) {
        is Number -> value.toDouble()
        is Boolean -> if (value) 1.0 else 0.0
        is String -> value.trim().toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    private fun equalValues(a: Any?, b: Any?): Boolean {
        if (a is Number || b is Number) {
            if ((a is Number || a is Boolean || a is String) && (b is Number || b is Boolean || b is String)) {
                return number(a) == number(b)
            }
        }
        return a == b
    }

    private sealed interface Node { fun eval(ctx: ConditionContext): Any? }
    private data class Lit(val value: Any?) : Node { override fun eval(ctx: ConditionContext) = value }
    private data class Var(val name: String) : Node { override fun eval(ctx: ConditionContext) = ctx.variable(name) }
    private data class Fn(val name: String, val args: List<Node>) : Node {
        override fun eval(ctx: ConditionContext) = ctx.call(name, args.map { it.eval(ctx) })
    }
    private data class Unary(val op: String, val value: Node) : Node {
        override fun eval(ctx: ConditionContext): Any? {
            val v = value.eval(ctx)
            return when (op) {
                "not" -> !truthy(v)
                "-" -> -number(v)
                else -> number(v)
            }
        }
    }
    private data class Binary(val op: String, val left: Node, val right: Node) : Node {
        override fun eval(ctx: ConditionContext): Any? {
            if (op == "and") return truthy(left.eval(ctx)) && truthy(right.eval(ctx))
            if (op == "or") return truthy(left.eval(ctx)) || truthy(right.eval(ctx))
            val a = left.eval(ctx)
            val b = right.eval(ctx)
            return when (op) {
                "==" -> equalValues(a, b)
                "!=" -> !equalValues(a, b)
                ">" -> compare(a, b) > 0
                ">=" -> compare(a, b) >= 0
                "<" -> compare(a, b) < 0
                "<=" -> compare(a, b) <= 0
                "+" -> if (a is String || b is String) a.toString() + b else number(a) + number(b)
                "-" -> number(a) - number(b)
                "*" -> number(a) * number(b)
                "/" -> number(b).takeIf { it != 0.0 }?.let { number(a) / it } ?: 0.0
                "%" -> number(b).takeIf { it != 0.0 }?.let { number(a) % it } ?: 0.0
                else -> throw IllegalArgumentException("未知运算符：$op")
            }
        }
        private fun compare(a: Any?, b: Any?): Int =
            if (a is Number && b is Number) number(a).compareTo(number(b)) else a.toString().compareTo(b.toString())
    }

    private enum class Kind { NUMBER, STRING, IDENT, SYMBOL, EOF }
    private data class Token(val kind: Kind, val text: String, val pos: Int)

    private class Lexer(private val source: String) {
        private var index = 0
        fun tokens(): List<Token> {
            val out = mutableListOf<Token>()
            while (index < source.length) {
                val c = source[index]
                when {
                    c.isWhitespace() -> index++
                    c.isDigit() -> {
                        val start = index
                        while (index < source.length && (source[index].isDigit() || source[index] == '.')) index++
                        out.add(Token(Kind.NUMBER, source.substring(start, index), start))
                    }
                    c == '"' || c == '\'' -> {
                        val start = index++
                        val sb = StringBuilder()
                        while (index < source.length && source[index] != c) {
                            val ch = source[index++]
                            if (ch == '\\' && index < source.length) {
                                when (val escaped = source[index++]) {
                                    'n' -> sb.append('\n')
                                    't' -> sb.append('\t')
                                    else -> sb.append(escaped)
                                }
                            } else sb.append(ch)
                        }
                        if (index >= source.length) throw error("字符串没有闭合", start)
                        index++
                        out.add(Token(Kind.STRING, sb.toString(), start))
                    }
                    c.isLetter() || c == '_' -> {
                        val start = index
                        while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_' || source[index] == '.')) index++
                        out.add(Token(Kind.IDENT, source.substring(start, index).lowercase(Locale.ROOT), start))
                    }
                    else -> {
                        val two = if (index + 1 < source.length) source.substring(index, index + 2) else ""
                        if (two in listOf(">=", "<=", "==", "!=")) {
                            out.add(Token(Kind.SYMBOL, two, index)); index += 2
                        } else if (c in "+-*/%()!,<>") {
                            out.add(Token(Kind.SYMBOL, c.toString(), index)); index++
                        } else throw error("无法识别的字符「$c」", index)
                    }
                }
            }
            out.add(Token(Kind.EOF, "", source.length))
            return out
        }
        private fun error(message: String, pos: Int) = IllegalArgumentException("$message（位置 $pos）")
    }

    private class Parser(private val tokens: List<Token>) {
        private var index = 0
        fun parseExpression(): Node = parseOr()
        fun expectEnd() { if (peek().kind != Kind.EOF) throw error("表达式末尾多出了「${peek().text}」", peek().pos) }
        private fun parseOr(): Node {
            var left = parseAnd()
            while (match("or")) left = Binary("or", left, parseAnd())
            return left
        }
        private fun parseAnd(): Node {
            var left = parseNot()
            while (match("and")) left = Binary("and", left, parseNot())
            return left
        }
        private fun parseNot(): Node = if (match("not") || match("!")) Unary("not", parseNot()) else parseComparison()
        private fun parseComparison(): Node {
            val left = parseAdditive()
            if (peek().kind == Kind.SYMBOL && peek().text in listOf(">", ">=", "<", "<=", "==", "!=")) {
                val op = tokens[index++].text
                return Binary(op, left, parseAdditive())
            }
            return left
        }
        private fun parseAdditive(): Node {
            var left = parseMultiplicative()
            while (peek().kind == Kind.SYMBOL && (peek().text == "+" || peek().text == "-")) {
                val op = tokens[index++].text
                left = Binary(op, left, parseMultiplicative())
            }
            return left
        }
        private fun parseMultiplicative(): Node {
            var left = parseUnary()
            while (peek().kind == Kind.SYMBOL && peek().text in listOf("*", "/", "%")) {
                val op = tokens[index++].text
                left = Binary(op, left, parseUnary())
            }
            return left
        }
        private fun parseUnary(): Node = when {
            match("-") -> Unary("-", parseUnary())
            match("+") -> Unary("+", parseUnary())
            else -> parsePrimary()
        }
        private fun parsePrimary(): Node {
            val token = peek()
            return when (token.kind) {
                Kind.NUMBER -> {
                    index++
                    try {
                        if (token.text.contains('.')) Lit(token.text.toDouble()) else Lit(token.text.toLong())
                    } catch (ex: NumberFormatException) { throw error("无效的数字「${token.text}」", token.pos) }
                }
                Kind.STRING -> { index++; Lit(token.text) }
                Kind.IDENT -> {
                    index++
                    if (token.text == "true") return Lit(true)
                    if (token.text == "false") return Lit(false)
                    if (match("(")) {
                        val args = mutableListOf<Node>()
                        if (!match(")")) {
                            do { args.add(parseExpression()) } while (match(","))
                            expect(")", "函数参数后缺少右括号")
                        }
                        Fn(token.text, args)
                    } else {
                        Var(token.text)
                    }
                }
                else -> {
                    if (match("(")) {
                        val inside = parseExpression()
                        expect(")", "缺少右括号")
                        inside
                    } else {
                        throw error("无法识别的符号「${token.text}」", token.pos)
                    }
                }
            }
        }
        private fun expect(text: String, message: String) { if (!match(text)) throw error("$message，却遇到了「${peek().text}」", peek().pos) }
        private fun match(text: String): Boolean {
            val t = peek()
            if (t.text == text && (t.kind == Kind.SYMBOL || t.kind == Kind.IDENT)) { index++; return true }
            return false
        }
        private fun peek(): Token = tokens[minOf(index, tokens.size - 1)]
        private fun error(message: String, pos: Int) = IllegalArgumentException("$message（位置 $pos）")
    }
}

class SessionContext(private val session: GameSession?, private val endingId: String? = session?.endingId) : ConditionContext {
    override fun variable(name: String): Any? {
        if (session == null) return if (name == "ending") endingId ?: "" else 0L
        return when (name) {
            "day" -> session.day.toLong()
            "alive_count" -> session.aliveCount().toLong()
            "dead_count" -> Role.values().count { !session.character(it).isAlive() }.toLong()
            "all_alive" -> session.allAlive()
            "any_alive" -> session.aliveCount() > 0
            "all_crazy" -> session.allCrazy()
            "any_crazy" -> Role.values().any { session.character(it).isPresent() && session.character(it).isCrazy() }
            "ending" -> endingId ?: ""
            "events_today" -> session.eventsToday.toLong()
            "events_done" -> session.eventsDone.toLong()
            else -> 0L
        }
    }

    override fun call(name: String, args: List<Any?>): Any? {
        if (session == null) return false
        return when (name) {
            "has", "has_item" -> {
                val item = args.firstOrNull()?.toString() ?: return false
                val count = args.getOrNull(1)?.let { toDouble(it).toInt() } ?: 1
                session.itemCount(item) >= count
            }
            "flag" -> args.firstOrNull()?.toString()?.let { session.flag(it) } ?: false
            "flag_value" -> args.firstOrNull()?.toString()?.let { session.flagValue(it).toLong() } ?: 0L
            "status", "has_status" -> {
                val role = Role.byId(args.getOrNull(0)?.toString())
                role != null && args.getOrNull(1)?.let { session.character(role).hasStatus(it.toString()) } == true
            }
            "alive" -> Role.byId(args.firstOrNull()?.toString())?.let { session.character(it).isAlive() } ?: false
            "present" -> Role.byId(args.firstOrNull()?.toString())?.let { session.character(it).isPresent() } ?: false
            "dead" -> Role.byId(args.firstOrNull()?.toString())?.let { !session.character(it).isAlive() } ?: false
            "missing" -> Role.byId(args.firstOrNull()?.toString())?.let { session.character(it).has(Status.MISSING) } ?: false
            "crazy" -> Role.byId(args.firstOrNull()?.toString())?.let { session.character(it).isCrazy() } ?: false
            "stat" -> {
                val role = Role.byId(args.getOrNull(0)?.toString()) ?: return 0L
                val c = session.character(role)
                when (args.getOrNull(1)?.toString()?.lowercase(Locale.ROOT)) {
                    "hunger" -> c.hunger.toLong()
                    "thirst" -> c.thirst.toLong()
                    "health" -> c.health.toLong()
                    "sanity" -> c.sanity.toLong()
                    else -> 0L
                }
            }
            "ending_is" -> endingId != null && endingId == args.firstOrNull()?.toString()
            else -> false
        }
    }

    private fun toDouble(value: Any?): Double = when (value) {
        is Number -> value.toDouble()
        else -> value?.toString()?.toDoubleOrNull() ?: 0.0
    }
}

object EffectEngine {
    fun apply(session: GameSession, effects: List<String>?) {
        effects?.forEach { applyOne(session, it) }
    }

    fun applyOne(session: GameSession, raw: String?) {
        if (raw.isNullOrBlank()) return
        val p = raw.trim().split(":")
        val op = p[0].lowercase(Locale.ROOT)
        when (op) {
            "give", "additem" -> { requireArgs(raw, p, 2, 3); session.addItem(p[1], if (p.size >= 3) intArg(p[2], raw) else 1) }
            "take", "removeitem" -> { requireArgs(raw, p, 2, 3); session.takeItem(p[1], if (p.size >= 3) intArg(p[2], raw) else 1) }
            "health", "hunger", "thirst", "sanity" -> {
                requireArgs(raw, p, 3, 3)
                val delta = intArg(p[2], raw)
                targets(session, p[1], raw).forEach { role ->
                    val c = session.character(role)
                    if (c.isAlive()) when (op) {
                        "health" -> c.health += delta
                        "hunger" -> c.hunger += delta
                        "thirst" -> c.thirst += delta
                        else -> c.sanity += delta
                    }
                }
            }
            "status", "addstatus", "removestatus" -> {
                val mode: String
                val statusId: String
                if (op == "status") { requireArgs(raw, p, 4, 4); mode = p[2].lowercase(Locale.ROOT); statusId = p[3] }
                else { requireArgs(raw, p, 3, 3); mode = if (op == "addstatus") "add" else "remove"; statusId = p[2] }
                val status = Status.byId(statusId) ?: throw IllegalArgumentException("效果中出现了未知状态：$raw")
                targets(session, p[1], raw).forEach { role ->
                    val c = session.character(role)
                    if (mode == "add") c.add(status) else if (mode == "remove") c.remove(status)
                    else throw IllegalArgumentException("状态操作只能是 add 或 remove：$raw")
                }
            }
            "kill" -> { requireArgs(raw, p, 2, 2); session.character(singleRole(p[1], raw)).kill() }
            "missing" -> { requireArgs(raw, p, 2, 2); session.character(singleRole(p[1], raw)).add(Status.MISSING) }
            "mutate" -> {
                requireArgs(raw, p, 2, 2)
                val c = session.character(singleRole(p[1], raw))
                if (c.isAlive()) c.add(Status.MUTANT)
            }
            "cure" -> { requireArgs(raw, p, 2, 2); targets(session, p[1], raw).forEach { session.character(it).remove(Status.SICK) } }
            "flag" -> {
                requireArgs(raw, p, 3, 4)
                val action = p[1].lowercase(Locale.ROOT)
                val key = p[2]
                val value = if (p.size >= 4) intArg(p[3], raw) else 1
                when (action) {
                    "set" -> session.setFlag(key, value)
                    "clear" -> session.setFlag(key, 0)
                    "inc", "add" -> session.incFlag(key, value)
                    "dec", "sub" -> session.incFlag(key, -value)
                    else -> throw IllegalArgumentException("效果中出现了未知的标记操作：$raw")
                }
            }
            "defend" -> { requireArgs(raw, p, 2, 2); session.defendedBunker += intArg(p[1], raw) }
            "none" -> Unit
            else -> throw IllegalArgumentException("未知效果：$raw")
        }
    }

    /** 合法时返回 null，否则返回中文错误原因；供加载与重载校验使用。 */
    fun validate(raw: String?, items: Map<String, ItemDef>): String? {
        if (raw.isNullOrBlank()) return "效果不能为空"
        return try {
            val p = raw.trim().split(":")
            when (p[0].lowercase(Locale.ROOT)) {
                "give", "additem", "take", "removeitem" -> {
                    requireArgs(raw, p, 2, 3)
                    if (!items.containsKey(p[1])) return "效果 $raw 引用了未知物品「${p[1]}」"
                    if (intArg(if (p.size >= 3) p[2] else "1", raw) <= 0) return "效果中的数量必须为正数：$raw"
                    null
                }
                "health", "hunger", "thirst", "sanity" -> { requireArgs(raw, p, 3, 3); checkTarget(p[1], raw); intArg(p[2], raw); null }
                "status" -> {
                    requireArgs(raw, p, 4, 4); checkTarget(p[1], raw)
                    if (p[2].lowercase(Locale.ROOT) !in listOf("add", "remove")) return "状态操作只能是 add 或 remove：$raw"
                    if (Status.byId(p[3]) == null) "效果中出现了未知状态：$raw" else null
                }
                "addstatus", "removestatus" -> {
                    requireArgs(raw, p, 3, 3); checkTarget(p[1], raw)
                    if (Status.byId(p[2]) == null) "效果中出现了未知状态：$raw" else null
                }
                "kill", "missing", "mutate", "cure" -> { requireArgs(raw, p, 2, 2); checkTarget(p[1], raw); null }
                "flag" -> {
                    requireArgs(raw, p, 3, 4)
                    if (p[1].lowercase(Locale.ROOT) !in listOf("set", "clear", "inc", "add", "dec", "sub")) "效果中出现了未知的标记操作：$raw"
                    else { if (p.size == 4) intArg(p[3], raw); null }
                }
                "defend" -> { requireArgs(raw, p, 2, 2); intArg(p[1], raw); null }
                "none" -> null
                else -> "未知效果「${p[0]}」"
            }
        } catch (ex: IllegalArgumentException) { ex.message }
    }

    private fun targets(session: GameSession, target: String, raw: String): List<Role> = when (target.lowercase(Locale.ROOT)) {
        "all", "*" -> Role.values().toList()
        "present", "alive" -> Role.values().filter { session.character(it).isAlive() }
        else -> listOf(singleRole(target, raw))
    }
    private fun singleRole(id: String, raw: String): Role = Role.byId(id) ?: throw IllegalArgumentException("效果 $raw 引用了未知角色「$id」")
    private fun checkTarget(target: String, raw: String) {
        if (target.lowercase(Locale.ROOT) in listOf("all", "*", "present", "alive")) return
        if (Role.byId(target) == null) throw IllegalArgumentException("效果 $raw 引用了未知角色「$target」")
    }
    private fun requireArgs(raw: String, p: List<String>, min: Int, max: Int) {
        if (p.size !in min..max) throw IllegalArgumentException("效果格式不正确：$raw")
    }
    private fun intArg(value: String, raw: String): Int = value.trim().toIntOrNull() ?: throw IllegalArgumentException("效果中需要整数：$raw")
}
