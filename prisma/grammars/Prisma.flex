package org.intellij.prisma.lang.lexer;

import com.intellij.lexer.FlexLexer;
import com.intellij.psi.tree.IElementType;
import com.intellij.openapi.util.text.StringUtil;
import static com.intellij.psi.TokenType.*;

import static org.intellij.prisma.lang.psi.PrismaElementTypes.*;
import static org.intellij.prisma.lang.psi.PrismaDocTokenTypes.*;
import static org.intellij.prisma.lang.PrismaContractKt.isPrismaContractText;

%%

%{
  public _PrismaLexer() {
    this((java.io.Reader)null);
  }

  private void handleNewLine() {
      if (yystate() == DECL && StringUtil.containsLineBreak(yytext())) {
          yybegin(YYINITIAL);
      }
  }

  /**
   * An unterminated backtick string ends at the start of the first later line that starts with `}`, as in the Prisma 8 tokenizer.
   * A later backtick would close the string, so the tokens after a cut string have a state that is not restartable.
   */
  private void cutUnterminatedBacktickString() {
      CharSequence text = yytext();
      int lineStart = nextLineStart(text, 1);
      while (lineStart >= 0) {
          int i = lineStart;
          while (i < text.length() && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) i++;
          if (i < text.length() && text.charAt(i) == '}') {
              yypushback(text.length() - lineStart);
              yybegin(CONTRACT_AFTER_CUT_STRING);
              return;
          }
          lineStart = nextLineStart(text, i);
      }
  }

  /** The offset after the next `\r\n`, `\r`, or `\n` at or after {@code from}, or -1. */
  private static int nextLineStart(CharSequence text, int from) {
      for (int i = from; i < text.length(); i++) {
          char c = text.charAt(i);
          if (c == '\n') return i + 1;
          if (c == '\r') return i + 1 < text.length() && text.charAt(i + 1) == '\n' ? i + 2 : i + 1;
      }
      return -1;
  }
%}

%class _PrismaLexer
%implements FlexLexer
%unicode
%function advance
%type IElementType

EOL_WS           = \n | \r | \r\n
LINE_WS          = [\ \t]
WHITE_SPACE_CHAR = {EOL_WS} | {LINE_WS}
WHITE_SPACE      = {WHITE_SPACE_CHAR}+
DIGIT            = [:digit:]

NAME_START       = [a-zA-Z]
NAME_BODY        = [a-zA-Z0-9\-_]
IDENTIFIER       = {NAME_START} ({NAME_BODY})*

STRING_LITERAL   = \"([^\\\"\r\n]|\\[^\r\n])*\"?
NUMERIC_LITERAL  = "-"? {DIGIT}+ ("." {DIGIT}+)?

TRIPLE_COMMENT   = "///" .*
DOUBLE_COMMENT   = "//" .*

BLOCK_COMMENT    = ("/*"{COMMENT_TAIL})|"/*"
DOC_COMMENT      = "/*""*"+([^"/""*"]{COMMENT_TAIL})?
COMMENT_TAIL     = ([^"*"]*("*"+[^"*""/"])?)*("*"+"/")?

// Ends where DOUBLE_COMMENT ends, so a comment that is not the directive keeps its Prisma 7 tokens
CONTRACT_DIRECTIVE_CANDIDATE = "//" " "* "use" .*

// Prisma 8: packages/1-framework/2-authoring/psl-parser/src/tokenizer.ts
CONTRACT_IDENT_START            = [\p{L}_]
CONTRACT_IDENT_PART             = [\p{L}_0-9\-]
CONTRACT_IDENTIFIER             = {CONTRACT_IDENT_START} {CONTRACT_IDENT_PART}*
CONTRACT_NUMERIC_LITERAL        = [+\-]? [0-9]+ ("." [0-9]+)?
CONTRACT_SPECIAL_NUMBER         = "NaN" | "Infinity" | "-Infinity"
CONTRACT_DQ_STRING              = \"([^\\\"\r\n]|\\[^])*\"?
CONTRACT_SQ_STRING              = '([^\\'\r\n]|\\[^])*'?
CONTRACT_BT_STRING              = `([^\\`]|\\[^])*`
CONTRACT_UNTERMINATED_BT_STRING = `([^\\`]|\\[^])*

%state DECL, BLOCK
%xstate CONTRACT, CONTRACT_AFTER_CUT_STRING

%%

<YYINITIAL> {CONTRACT_DIRECTIVE_CANDIDATE} {
    // The text from the file start, so the lexer and the parser check the same text with the same function.
    // The text has one character after the comment, so the check sees the line terminator, as a check of the whole text does.
    if (isPrismaContractText(zzBuffer.subSequence(0, Math.min(zzMarkedPos + 1, zzEndRead)))) yybegin(CONTRACT);
    return DOUBLE_COMMENT;
}

<CONTRACT, CONTRACT_AFTER_CUT_STRING> {
    "{"                    { return LBRACE; }
    "}"                    { return RBRACE; }
    "("                    { return LPAREN; }
    ")"                    { return RPAREN; }
    "["                    { return LBRACKET; }
    "]"                    { return RBRACKET; }
    "="                    { return EQ; }
    "."                    { return DOT; }
    ":"                    { return COLON; }
    "?"                    { return QUEST; }
    "+"                    { return PLUS; }
    "@"                    { return AT; }
    "@@"                   { return ATAT; }
    ","                    { return COMMA; }

    "-Infinity" {CONTRACT_IDENT_PART}+ { yypushback(yylength() - 1); return BAD_CHARACTER; }
    {CONTRACT_SPECIAL_NUMBER}         { return NUMERIC_LITERAL; }
    {CONTRACT_IDENTIFIER}             { return IDENTIFIER; }
    {CONTRACT_NUMERIC_LITERAL}        { return NUMERIC_LITERAL; }
    {CONTRACT_DQ_STRING}              { return STRING_LITERAL; }
    {CONTRACT_SQ_STRING}              { return STRING_LITERAL; }
    {CONTRACT_BT_STRING}              { return STRING_LITERAL; }
    {CONTRACT_UNTERMINATED_BT_STRING} { cutUnterminatedBacktickString(); return STRING_LITERAL; }
    {WHITE_SPACE}                     { return WHITE_SPACE; }

    {TRIPLE_COMMENT}       { return TRIPLE_COMMENT; }
    {DOUBLE_COMMENT}       { return DOUBLE_COMMENT; }
    {DOC_COMMENT}          { return DOC_COMMENT; }
    {BLOCK_COMMENT}        { return BLOCK_COMMENT; }

    [^]                    { return BAD_CHARACTER; }
}

<YYINITIAL> {
    "model"            { yybegin(DECL); return MODEL; }
    "type"             { yybegin(DECL); return TYPE; }
    "view"             { yybegin(DECL); return VIEW; }
    "enum"             { yybegin(DECL); return ENUM; }
    "generator"        { yybegin(DECL); return GENERATOR; }
    "datasource"       { yybegin(DECL); return DATASOURCE; }
}

"Unsupported"          { return UNSUPPORTED; }

"{"                    { yybegin(BLOCK); return LBRACE; }
"}"                    { yybegin(YYINITIAL); return RBRACE; }
"("                    { return LPAREN; }
")"                    { return RPAREN; }
"["                    { return LBRACKET; }
"]"                    { return RBRACKET; }
"="                    { return EQ; }
"."                    { return DOT; }
":"                    { return COLON; }
"?"                    { return QUEST; }
"!"                    { return EXCL; }
"@"                    { return AT; }
"@@"                   { return ATAT; }
","                    { return COMMA; }

{IDENTIFIER}           { return IDENTIFIER; }
{NUMERIC_LITERAL}      { return NUMERIC_LITERAL; }
{STRING_LITERAL}       { return STRING_LITERAL; }
{WHITE_SPACE}          { handleNewLine(); return WHITE_SPACE; }

{TRIPLE_COMMENT}       { return TRIPLE_COMMENT; }
{DOUBLE_COMMENT}       { return DOUBLE_COMMENT; }
{DOC_COMMENT}          { return DOC_COMMENT; }
{BLOCK_COMMENT}        { return BLOCK_COMMENT; }

[^]                    { return BAD_CHARACTER; }