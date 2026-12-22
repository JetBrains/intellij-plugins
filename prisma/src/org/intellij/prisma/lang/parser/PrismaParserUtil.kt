package org.intellij.prisma.lang.parser

import com.intellij.lang.PsiBuilder
import com.intellij.lang.PsiBuilderUtil
import com.intellij.lang.WhitespacesBinders
import com.intellij.lang.parser.GeneratedParserUtilBase
import com.intellij.openapi.util.Key
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.intellij.prisma.PRISMA_BUNDLE
import org.intellij.prisma.PrismaBundle
import org.intellij.prisma.lang.psi.PRISMA_COMMENTS
import org.intellij.prisma.lang.psi.PrismaElementTypes
import org.jetbrains.annotations.PropertyKey

/**
 * The keywords that the parser accepts as a keyword token or as an identifier with the keyword text.
 * The Prisma 7 lexer gives `model`, `type` and `enum` a keyword token at the top level.
 * It gives `Unsupported` a keyword token in each position.
 * The contract lexer gives an identifier. No lexer gives a token for `namespace`, `types`, `mixin` or `capabilities`.
 * The key is the token name in the grammar. Grammar-Kit passes a token text as a token parser, not as a string.
 */
private val KEYWORDS: Map<String, Keyword> = mapOf(
  "MODEL" to Keyword(PrismaElementTypes.MODEL, "model"),
  "TYPE" to Keyword(PrismaElementTypes.TYPE, "type"),
  "ENUM" to Keyword(PrismaElementTypes.ENUM, "enum"),
  "NAMESPACE" to Keyword(PrismaElementTypes.NAMESPACE, "namespace"),
  "TYPES" to Keyword(PrismaElementTypes.TYPES, "types"),
  "MIXIN" to Keyword(PrismaElementTypes.MIXIN, "mixin"),
  "CAPABILITIES" to Keyword(PrismaElementTypes.CAPABILITIES, "capabilities"),
  "UNSUPPORTED" to Keyword(PrismaElementTypes.UNSUPPORTED, "Unsupported"),
)

/**
 * A keyword of [KEYWORDS]: the keyword token and the text of the keyword in the source.
 */
private class Keyword(val type: IElementType, val text: String)

/**
 * The keywords that have no mixins (`KEYWORDS_WITHOUT_MIXINS` in the Prisma 8 parser).
 */
private val KEYWORDS_WITHOUT_MIXINS = setOf("namespace", "types", "mixin")

/**
 * The keyword tokens that open a declaration. Only the Prisma 7 lexer gives them, so they mark a Prisma 7 declaration.
 */
private val PRISMA_7_DECLARATION_KEYWORDS = TokenSet.create(
  PrismaElementTypes.MODEL,
  PrismaElementTypes.TYPE,
  PrismaElementTypes.VIEW,
  PrismaElementTypes.ENUM,
  PrismaElementTypes.GENERATOR,
  PrismaElementTypes.DATASOURCE,
)

/**
 * `true` while the parser is in a top-level declaration that a Prisma 7 keyword token opens.
 */
private val LINE_BOUND = Key.create<Boolean>("prisma.parser.line.bound")

private val OPENING_BRACKETS = setOf(PrismaElementTypes.LPAREN, PrismaElementTypes.LBRACKET, PrismaElementTypes.LBRACE)
private val CLOSING_BRACKETS = setOf(PrismaElementTypes.RPAREN, PrismaElementTypes.RBRACKET, PrismaElementTypes.RBRACE)

class PrismaParserUtil : GeneratedParserUtilBase() {
  companion object {
    /**
     * Parses [rule] and reports the tokens that it consumes as the error [messageKey].
     * Returns `false` and consumes nothing when [rule] fails.
     */
    @JvmStatic
    fun consumeWithError(
      b: PsiBuilder,
      level: Int,
      rule: Parser,
      @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String
    ): Boolean {
      val marker = b.mark()
      val result = rule.parse(b, level)
      if (result) {
        marker.error(PrismaBundle.message(messageKey))
      }
      else {
        marker.rollbackTo()
      }
      return result
    }

    /**
     * `true` when a line break comes before the current token, in the whitespace or in a comment since the previous token.
     * As `newlineBefore` of the Prisma 8 parser, a block comment that spans lines counts as a line break.
     */
    @JvmStatic
    fun isNewLine(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int): Boolean {
      var step = -1
      while (true) {
        val type = b.rawLookup(step) ?: return true
        if (type != TokenType.WHITE_SPACE && type !in PRISMA_COMMENTS) return false
        if (PsiBuilderUtil.rawTokenText(b, step).contains('\n')) return true
        step--
      }
    }

    /**
     * Parses a top-level declaration with [declaration].
     * A declaration that a Prisma 7 keyword token opens is line-bound: a member of it stays on its line, as in the Prisma 7 parser.
     * The parser reads the dialect from the token, not from the directive.
     */
    @JvmStatic
    fun lineBoundDeclaration(b: PsiBuilder, level: Int, declaration: Parser): Boolean {
      val previous = b.getUserData(LINE_BOUND)
      b.putUserData(LINE_BOUND, b.tokenType in PRISMA_7_DECLARATION_KEYWORDS)
      try {
        return declaration.parse(b, level)
      }
      finally {
        b.putUserData(LINE_BOUND, previous)
      }
    }

    /**
     * `true` when a line of a line-bound declaration ends before the current token: at a line break or at the end of the file.
     * The line is the header line or the line of a member. Consumes nothing.
     */
    @JvmStatic
    fun atLineEnd(b: PsiBuilder, level: Int): Boolean = b.getUserData(LINE_BOUND) == true && (b.eof() || isNewLine(b, level))

    /**
     * `false` when the line of a member of a line-bound declaration ends before the current token. Consumes nothing.
     */
    @JvmStatic
    fun onMemberLine(b: PsiBuilder, level: Int): Boolean = !atLineEnd(b, level)

    /**
     * Ends a part of a member at the line end in a line-bound declaration.
     * Reports the error [messageKey] after the previous token and consumes nothing, so the next line starts the next member.
     * Returns `false` when the part can go on.
     */
    @JvmStatic
    fun memberLineEnd(b: PsiBuilder, level: Int, @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String): Boolean {
      if (!atLineEnd(b, level)) return false
      errorAfterPreviousToken(b, messageKey)
      return true
    }

    /**
     * Consumes the keyword [tokenName]: the keyword token of the Prisma 7 lexer,
     * or an identifier with the keyword text of the contract lexer as that keyword token.
     * The parser reads the dialect from the tokens, not from the directive.
     * The Prisma 7 lexer gives the token of a declaration keyword only at the top level.
     * So such a keyword in a block is an identifier in both dialects.
     * `Unsupported` is a keyword token in each position of a Prisma 7 file.
     * The identifier becomes a collapsed marker, so a rollback restores the identifier. A token remap does not survive a rollback.
     */
    @JvmStatic
    fun keyword(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int, tokenName: String): Boolean {
      val keyword = KEYWORDS.getValue(tokenName)
      when {
        b.tokenType == keyword.type -> b.advanceLexer()
        isIdentifier(b, keyword.text) -> consumeAs(b, keyword.type)
        else -> return false
      }
      return true
    }

    private fun isIdentifier(b: PsiBuilder, text: String): Boolean = b.tokenType == PrismaElementTypes.IDENTIFIER && b.tokenText == text

    private fun isKeyword(b: PsiBuilder, keyword: Keyword): Boolean = b.tokenType == keyword.type || isIdentifier(b, keyword.text)

    /**
     * `true` when the current token is an identifier with [text]. Consumes nothing.
     */
    @JvmStatic
    fun atText(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int, text: String): Boolean = isIdentifier(b, text)

    /**
     * `true` when the current token is the keyword [tokenName], as a token or as an identifier with the keyword text.
     * Consumes nothing.
     */
    @JvmStatic
    fun atKeyword(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int, tokenName: String): Boolean =
      isKeyword(b, KEYWORDS.getValue(tokenName))

    /**
     * Reports an error before the current token and consumes nothing, so the parser still reads the construct.
     */
    @JvmStatic
    fun emptyError(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int,
                   @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String): Boolean {
      val marker = b.mark()
      marker.error(PrismaBundle.message(messageKey))
      // Places the error after the preceding whitespace, right before the reported token
      marker.setCustomEdgeTokenBinders(WhitespacesBinders.GREEDY_RIGHT_BINDER, WhitespacesBinders.GREEDY_RIGHT_BINDER)
      return true
    }

    /**
     * Reports an error right after the previous token, so the enclosing element does not take the next line.
     * The builder puts an error without tokens before the whitespace.
     */
    private fun errorAfterPreviousToken(b: PsiBuilder, @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String) {
      b.mark().error(PrismaBundle.message(messageKey))
    }

    /**
     * Consumes the `:` and `.` segments of a qualified name after its first identifier.
     * As in the Prisma 8 parser, a name has at most one `:` segment and then at most one `.` segment,
     * and a segment stays on the line of its name.
     */
    @JvmStatic
    fun qualifiedNameTail(b: PsiBuilder, level: Int): Boolean {
      consumeQualifiedSegments(b, level, PrismaElementTypes.COLON)
      consumeQualifiedSegments(b, level, PrismaElementTypes.DOT)
      return true
    }

    private fun consumeQualifiedSegments(b: PsiBuilder, level: Int, separator: IElementType, seenBefore: Int = 0) {
      var seen = seenBefore
      while (b.tokenType == separator && !isNewLine(b, level)) {
        seen++
        val marker = b.mark()
        b.advanceLexer()
        val hasName = b.tokenType == PrismaElementTypes.IDENTIFIER && !isNewLine(b, level)
        if (hasName) b.advanceLexer()
        when {
          seen > 1 -> marker.error(PrismaBundle.message("parser.qualified.name.too.many.segments"))
          !hasName -> marker.error(PrismaBundle.message("parser.qualified.name.missing.segment"))
          else -> marker.drop()
        }
      }
    }

    /**
     * Consumes an attribute name as a path expression, as the qualified name of the Prisma 8 parser.
     * The `:` segment stays in the first path. A missing name, a missing segment, and a segment after the first `.` are errors.
     * In a line-bound declaration, the name stays on the line of `@`.
     */
    @JvmStatic
    fun attributeName(b: PsiBuilder, level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.IDENTIFIER || atLineEnd(b, level)) {
        errorAfterPreviousToken(b, "parser.attribute.name.expected")
        return true
      }
      val path = b.mark()
      b.advanceLexer()
      consumeQualifiedSegments(b, level, PrismaElementTypes.COLON)
      path.done(PrismaElementTypes.PATH_EXPRESSION)
      if (b.tokenType == PrismaElementTypes.DOT && !isNewLine(b, level) && isNameAfterSeparator(b, level)) {
        val memberAccess = path.precede()
        b.advanceLexer()
        b.advanceLexer()
        memberAccess.done(PrismaElementTypes.PATH_EXPRESSION)
        consumeQualifiedSegments(b, level, PrismaElementTypes.DOT, seenBefore = 1)
      }
      else {
        consumeQualifiedSegments(b, level, PrismaElementTypes.DOT)
      }
      return true
    }

    private fun isNameAfterSeparator(b: PsiBuilder, level: Int): Boolean {
      val marker = b.mark()
      b.advanceLexer()
      val result = b.tokenType == PrismaElementTypes.IDENTIFIER && !isNewLine(b, level)
      marker.rollbackTo()
      return result
    }

    /**
     * Consumes the name after `.` in a path. The name stays on the line of `.`, and a missing name is an error.
     */
    @JvmStatic
    fun pathMemberName(b: PsiBuilder, level: Int): Boolean {
      if (b.tokenType == PrismaElementTypes.IDENTIFIER && !isNewLine(b, level)) {
        b.advanceLexer()
      }
      else {
        errorAfterPreviousToken(b, "parser.qualified.name.missing.segment")
      }
      return true
    }

    /**
     * Consumes a capability key `prefix.name`, as `parseCapabilityKey` of the Prisma 8 parser.
     * A key stays on one line. A key with another number of names is an error, and so is a key on the line of the member before it.
     * A key has no value, so the rest of its line goes into an error.
     */
    @JvmStatic
    fun capabilityKey(b: PsiBuilder, level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.IDENTIFIER) return false
      val sharesLine = !isNewLine(b, level) && !isAfterOpeningBrace(b)
      val key = b.mark()
      val text = StringBuilder(b.tokenText.orEmpty())
      var names = 1
      var isComplete = true
      b.advanceLexer()
      while (isComplete && b.tokenType == PrismaElementTypes.DOT && !isNewLine(b, level)) {
        text.append('.')
        b.advanceLexer()
        isComplete = b.tokenType == PrismaElementTypes.IDENTIFIER && !isNewLine(b, level)
        if (isComplete) {
          text.append(b.tokenText)
          names++
          b.advanceLexer()
        }
      }
      val isKey = isComplete && names == 2
      when {
        !isKey -> key.error(PrismaBundle.message("parser.capability.key.expected", text))
        sharesLine -> key.error(PrismaBundle.message("parser.capability.key.own.line", text))
        else -> key.drop()
      }
      capabilityKeyLeftover(b, level, text.toString(), hasError = !isKey || sharesLine)
      return true
    }

    /**
     * Consumes the tokens after a capability key to the end of the line.
     * As in the Prisma 8 parser, a `=` is always an error. Another token is an error only when the key has none.
     */
    private fun capabilityKeyLeftover(b: PsiBuilder, level: Int, key: String, hasError: Boolean) {
      if (b.eof() || b.tokenType == PrismaElementTypes.RBRACE || isNewLine(b, level)) return
      val marker = b.mark()
      val isValue = b.tokenType == PrismaElementTypes.EQ
      val text = b.tokenText.orEmpty()
      skipToLineEnd(b, level)
      when {
        isValue -> marker.error(PrismaBundle.message("parser.capability.key.with.value", key))
        hasError -> marker.drop()
        else -> marker.error(PrismaBundle.message("parser.unexpected.in.capabilities", text))
      }
    }

    private fun isAfterOpeningBrace(b: PsiBuilder): Boolean {
      var step = -1
      while (b.rawLookup(step) == TokenType.WHITE_SPACE || b.rawLookup(step) in PRISMA_COMMENTS) step--
      return b.rawLookup(step) == PrismaElementTypes.LBRACE
    }

    /**
     * `true` when the current token is a backtick string. Consumes nothing.
     */
    @JvmStatic
    fun atBacktickString(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int): Boolean =
      b.tokenType == PrismaElementTypes.STRING_LITERAL && b.tokenText?.startsWith('`') == true

    /**
     * `true` when the current token is a string without its closing quote. Consumes nothing.
     * As in `isTerminatedStringLiteral` of the Prisma 8 parser, a quote after an odd number of backslashes is escaped.
     */
    @JvmStatic
    fun atUnterminatedString(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.STRING_LITERAL) return false
      val text = b.tokenText ?: return false
      val quote = text.first()
      if (text.length < 2 || text.last() != quote) return true
      val backslashes = text.length - 1 - text.dropLast(1).trimEnd('\\').length
      return backslashes % 2 == 1
    }

    /**
     * Reports a missing comma when the next object literal key follows a field. Consumes nothing.
     */
    @JvmStatic
    fun missingCommaBeforeKey(b: PsiBuilder, level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.IDENTIFIER && b.tokenType != PrismaElementTypes.STRING_LITERAL) return false
      return emptyError(b, level, "parser.object.literal.missing.comma")
    }

    /**
     * Consumes `keyword mixin` when the identifier `mixin` follows the keyword [tokenName], a keyword name of [KEYWORDS].
     * The keyword is a keyword token or an identifier.
     * After a keyword token of the Prisma 7 lexer, `mixin` is a keyword only when a mixin name follows it on its line.
     * Without that name, `mixin` is the name of the declaration, as in the Prisma 7 parser: `model mixin {` is a model.
     * Each identifier becomes a collapsed marker, so a rollback restores the identifiers.
     */
    @JvmStatic
    fun mixinHeader(b: PsiBuilder, level: Int, tokenName: String): Boolean {
      val keyword = KEYWORDS.getValue(tokenName)
      if (!isKeyword(b, keyword)) return false
      if (b.tokenType == keyword.type && !isNameAfterMixin(b, level)) return false
      return consumeMixinHeader(b, keyword.type)
    }

    /**
     * `true` when an identifier follows the two tokens of `keyword mixin` on the line of `mixin`. Consumes nothing.
     */
    private fun isNameAfterMixin(b: PsiBuilder, level: Int): Boolean {
      val marker = b.mark()
      b.advanceLexer()
      b.advanceLexer()
      val result = b.tokenType == PrismaElementTypes.IDENTIFIER && !isNewLine(b, level)
      marker.rollbackTo()
      return result
    }

    /**
     * Consumes `keyword mixin` when the identifier `mixin` follows a generic block keyword.
     * A generic block keyword is an identifier that has no mixin rule of its own.
     * The mixin rules of `model`, `type`, `enum`, `namespace`, `types` and `capabilities` come first in the grammar and take their keywords.
     */
    @JvmStatic
    fun blockMixinHeader(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.IDENTIFIER) return false
      return consumeMixinHeader(b, PrismaElementTypes.BLOCK_KEYWORD)
    }

    /**
     * Consumes the current token as [keywordType] and the identifier `mixin` after it. Returns `false` when no `mixin` follows.
     */
    private fun consumeMixinHeader(b: PsiBuilder, keywordType: IElementType): Boolean {
      val keywordText = b.tokenText ?: return false
      if (!isMixinAhead(b)) return false

      if (keywordText in KEYWORDS_WITHOUT_MIXINS) {
        val marker = b.mark()
        marker.error(PrismaBundle.message("parser.mixin.not.allowed", keywordText))
        marker.setCustomEdgeTokenBinders(WhitespacesBinders.GREEDY_RIGHT_BINDER, WhitespacesBinders.GREEDY_RIGHT_BINDER)
      }
      if (b.tokenType == keywordType) b.advanceLexer() else consumeAs(b, keywordType)
      check(b.tokenType == PrismaElementTypes.IDENTIFIER)
      consumeAs(b, PrismaElementTypes.MIXIN)
      return true
    }

    private fun isMixinAhead(b: PsiBuilder): Boolean {
      val marker = b.mark()
      b.advanceLexer()
      val result = isIdentifier(b, KEYWORDS.getValue("MIXIN").text)
      marker.rollbackTo()
      return result
    }

    /**
     * Consumes the keyword of a generic block: an identifier that is not a reserved keyword.
     * The rules of the reserved keywords `model`, `namespace`, `type`, `types` and `capabilities` come first in the grammar and take their keywords
     * (`RESERVED_BLOCK_KEYWORDS` in the Prisma 8 parser).
     * A keyword token of the Prisma 7 lexer never opens a generic block.
     */
    @JvmStatic
    fun blockKeyword(b: PsiBuilder, @Suppress("UNUSED_PARAMETER") level: Int): Boolean {
      if (b.tokenType != PrismaElementTypes.IDENTIFIER) return false
      consumeAs(b, PrismaElementTypes.BLOCK_KEYWORD)
      return true
    }

    /**
     * Consumes the current token as a leaf of [type]. Unlike a token remap, a rollback undoes it.
     */
    private fun consumeAs(b: PsiBuilder, type: IElementType) {
      val marker = b.mark()
      b.advanceLexer()
      marker.collapse(type)
    }

    /**
     * Reports a block declaration without `{` and skips to the end of the line or to `}`, as `recoverToSyncPoint` of the Prisma 8 parser.
     * The skipped tokens go into the error.
     * The block rule of the body comes first in the grammar and takes `{`, so this rule always succeeds.
     */
    @JvmStatic
    fun missingBlock(b: PsiBuilder, level: Int): Boolean {
      val marker = b.mark()
      skipToLineEnd(b, level)
      marker.error(PrismaBundle.message("parser.block.lbrace.expected"))
      return true
    }

    /**
     * Skips the tokens to the end of the line or to `}`.
     */
    private fun skipToLineEnd(b: PsiBuilder, level: Int) {
      while (!b.eof() && !isNewLine(b, level) && b.tokenType != PrismaElementTypes.RBRACE) {
        b.advanceLexer()
      }
    }

    /**
     * Parses a part of a member with [part], such as an entry value or an argument list.
     * As `consumeLeftover` of the Prisma 8 parser, a part that is not closed consumes the rest of its line into an error
     * with [messageKey], so a name after the part does not start the next member.
     */
    @JvmStatic
    fun withLeftover(b: PsiBuilder, level: Int, part: Parser, @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String): Boolean {
      val start = b.currentOffset
      if (!part.parse(b, level)) return false
      // The bracket count reads only the token types, so a closed part does not read the text
      if (!isUnclosed(b, start) || b.eof() || b.tokenType == PrismaElementTypes.RBRACE || isNewLine(b, level)) return true
      val marker = b.mark()
      val text = b.tokenText.orEmpty()
      skipToLineEnd(b, level)
      marker.error(PrismaBundle.message(messageKey, text))
      return true
    }

    /**
     * `true` when the tokens from [start] to the current token open more brackets than they close.
     */
    private fun isUnclosed(b: PsiBuilder, start: Int): Boolean {
      var depth = 0
      var step = -1
      while (b.rawTokenTypeStart(step) >= start) {
        when (b.rawLookup(step)) {
          in OPENING_BRACKETS -> depth++
          in CLOSING_BRACKETS -> depth--
        }
        step--
      }
      return depth > 0
    }

    /**
     * Reports the current token as an error and skips to the end of the line or to `}`, as the Prisma 8 parser does.
     */
    @JvmStatic
    fun consumeInvalid(b: PsiBuilder, level: Int, @PropertyKey(resourceBundle = PRISMA_BUNDLE) messageKey: String): Boolean {
      if (b.eof()) return false
      val marker = b.mark()
      b.advanceLexer()
      skipToLineEnd(b, level)
      marker.error(PrismaBundle.message(messageKey))
      return true
    }
  }
}