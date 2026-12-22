// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.parser;

import com.intellij.lang.PsiBuilder;
import com.intellij.lang.PsiBuilder.Marker;
import static org.intellij.prisma.lang.psi.PrismaElementTypes.*;
import static org.intellij.prisma.lang.parser.PrismaParserUtil.*;
import com.intellij.psi.tree.IElementType;
import com.intellij.lang.ASTNode;
import com.intellij.psi.tree.TokenSet;
import com.intellij.lang.PsiParser;
import com.intellij.lang.LightPsiParser;

@SuppressWarnings({"SimplifiableIfStatement", "UnusedAssignment"})
public class PrismaParser implements PsiParser, LightPsiParser {

  public ASTNode parse(IElementType t, PsiBuilder b) {
    parseLight(t, b);
    return b.getTreeBuilt();
  }

  public void parseLight(IElementType t, PsiBuilder b) {
    boolean r;
    b = adapt_builder_(t, b, this, EXTENDS_SETS_);
    Marker m = enter_section_(b, 0, _COLLAPSE_, null);
    r = parse_root_(t, b);
    exit_section_(b, 0, m, t, r, true, TRUE_CONDITION);
  }

  protected boolean parse_root_(IElementType t, PsiBuilder b) {
    return parse_root_(t, b, 0);
  }

  static boolean parse_root_(IElementType t, PsiBuilder b, int l) {
    return Schema(b, l + 1);
  }

  public static final TokenSet[] EXTENDS_SETS_ = new TokenSet[] {
    create_token_set_(ARGUMENT, NAMED_ARGUMENT, VALUE_ARGUMENT),
    create_token_set_(FIELD_TYPE, LIST_TYPE, NULLABLE_ELEMENT_LIST_TYPE, NULLABLE_ELEMENT_OPTIONAL_LIST_TYPE,
      OPTIONAL_TYPE, SINGLE_TYPE, UNSUPPORTED_OPTIONAL_LIST_TYPE),
    create_token_set_(ARRAY_EXPRESSION, EXPRESSION, FUNCTION_CALL, LITERAL_EXPRESSION,
      NUMERIC_LITERAL_EXPRESSION, OBJECT_LITERAL_EXPRESSION, PATH_EXPRESSION, STRING_LITERAL_EXPRESSION,
      TAGGED_LITERAL_EXPRESSION),
  };

  /* ********************************************************** */
  // ModelMixin
  //     | TypeMixin
  //     | EnumMixin
  //     | NamespaceMixin
  //     | TypesMixin
  //     | CapabilitiesMixin
  //     | MixinMixin
  //     | MixinDeclaration
  static boolean AnyMixinDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "AnyMixinDeclaration")) return false;
    boolean r;
    r = ModelMixin(b, l + 1);
    if (!r) r = TypeMixin(b, l + 1);
    if (!r) r = EnumMixin(b, l + 1);
    if (!r) r = NamespaceMixin(b, l + 1);
    if (!r) r = TypesMixin(b, l + 1);
    if (!r) r = CapabilitiesMixin(b, l + 1);
    if (!r) r = MixinMixin(b, l + 1);
    if (!r) r = MixinDeclaration(b, l + 1);
    return r;
  }

  /* ********************************************************** */
  // NamedArgument | ValueArgument
  public static boolean Argument(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "Argument")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _COLLAPSE_, ARGUMENT, "<argument>");
    r = NamedArgument(b, l + 1);
    if (!r) r = ValueArgument(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // '(' [<<onMemberLine>> Argument (',' <<onMemberLine>> Argument)*] [<<onMemberLine>> ','] (<<memberLineEnd "parser.expected.rparen">> | ')')
  public static boolean ArgumentsList(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList")) return false;
    if (!nextTokenIs(b, LPAREN)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, ARGUMENTS_LIST, null);
    r = consumeToken(b, LPAREN);
    p = r; // pin = 1
    r = r && report_error_(b, ArgumentsList_1(b, l + 1));
    r = p && report_error_(b, ArgumentsList_2(b, l + 1)) && r;
    r = p && ArgumentsList_3(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [<<onMemberLine>> Argument (',' <<onMemberLine>> Argument)*]
  private static boolean ArgumentsList_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_1")) return false;
    ArgumentsList_1_0(b, l + 1);
    return true;
  }

  // <<onMemberLine>> Argument (',' <<onMemberLine>> Argument)*
  private static boolean ArgumentsList_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = onMemberLine(b, l + 1);
    r = r && Argument(b, l + 1);
    r = r && ArgumentsList_1_0_2(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // (',' <<onMemberLine>> Argument)*
  private static boolean ArgumentsList_1_0_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_1_0_2")) return false;
    while (true) {
      int c = current_position_(b);
      if (!ArgumentsList_1_0_2_0(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "ArgumentsList_1_0_2", c)) break;
    }
    return true;
  }

  // ',' <<onMemberLine>> Argument
  private static boolean ArgumentsList_1_0_2_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_1_0_2_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, COMMA);
    r = r && onMemberLine(b, l + 1);
    r = r && Argument(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // [<<onMemberLine>> ',']
  private static boolean ArgumentsList_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_2")) return false;
    ArgumentsList_2_0(b, l + 1);
    return true;
  }

  // <<onMemberLine>> ','
  private static boolean ArgumentsList_2_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_2_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = onMemberLine(b, l + 1);
    r = r && consumeToken(b, COMMA);
    exit_section_(b, m, null, r);
    return r;
  }

  // <<memberLineEnd "parser.expected.rparen">> | ')'
  private static boolean ArgumentsList_3(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArgumentsList_3")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = memberLineEnd(b, l + 1, "parser.expected.rparen");
    if (!r) r = consumeToken(b, RPAREN);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // '[' [<<onMemberLine>> Expression (',' <<onMemberLine>> Expression)* [<<onMemberLine>> ',']] (<<memberLineEnd "parser.expected.rbracket">> | ']')
  public static boolean ArrayExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression")) return false;
    if (!nextTokenIs(b, LBRACKET)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, ARRAY_EXPRESSION, null);
    r = consumeToken(b, LBRACKET);
    p = r; // pin = 1
    r = r && report_error_(b, ArrayExpression_1(b, l + 1));
    r = p && ArrayExpression_2(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [<<onMemberLine>> Expression (',' <<onMemberLine>> Expression)* [<<onMemberLine>> ',']]
  private static boolean ArrayExpression_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1")) return false;
    ArrayExpression_1_0(b, l + 1);
    return true;
  }

  // <<onMemberLine>> Expression (',' <<onMemberLine>> Expression)* [<<onMemberLine>> ',']
  private static boolean ArrayExpression_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = onMemberLine(b, l + 1);
    r = r && Expression(b, l + 1);
    r = r && ArrayExpression_1_0_2(b, l + 1);
    r = r && ArrayExpression_1_0_3(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // (',' <<onMemberLine>> Expression)*
  private static boolean ArrayExpression_1_0_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1_0_2")) return false;
    while (true) {
      int c = current_position_(b);
      if (!ArrayExpression_1_0_2_0(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "ArrayExpression_1_0_2", c)) break;
    }
    return true;
  }

  // ',' <<onMemberLine>> Expression
  private static boolean ArrayExpression_1_0_2_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1_0_2_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, COMMA);
    r = r && onMemberLine(b, l + 1);
    r = r && Expression(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // [<<onMemberLine>> ',']
  private static boolean ArrayExpression_1_0_3(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1_0_3")) return false;
    ArrayExpression_1_0_3_0(b, l + 1);
    return true;
  }

  // <<onMemberLine>> ','
  private static boolean ArrayExpression_1_0_3_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_1_0_3_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = onMemberLine(b, l + 1);
    r = r && consumeToken(b, COMMA);
    exit_section_(b, m, null, r);
    return r;
  }

  // <<memberLineEnd "parser.expected.rbracket">> | ']'
  private static boolean ArrayExpression_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ArrayExpression_2")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = memberLineEnd(b, l + 1, "parser.expected.rbracket");
    if (!r) r = consumeToken(b, RBRACKET);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<withLeftover ArgumentsList "parser.unexpected.in.attribute.arguments">> | ArgumentsList
  static boolean AttributeArguments(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "AttributeArguments")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = withLeftover(b, l + 1, PrismaParser::ArgumentsList, "parser.unexpected.in.attribute.arguments");
    if (!r) r = ArgumentsList(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<attributeName>> | PathExpression
  static boolean AttributeName(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "AttributeName")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = attributeName(b, l + 1);
    if (!r) r = PathExpression(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // '@@' AttributeName AttributeArguments?
  public static boolean BlockAttribute(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "BlockAttribute")) return false;
    if (!nextTokenIs(b, ATAT)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, BLOCK_ATTRIBUTE, null);
    r = consumeToken(b, ATAT);
    p = r; // pin = 1
    r = r && report_error_(b, AttributeName(b, l + 1));
    r = p && BlockAttribute_2(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // AttributeArguments?
  private static boolean BlockAttribute_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "BlockAttribute_2")) return false;
    AttributeArguments(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // '{' CapabilitiesMember* '}'
  public static boolean CapabilitiesBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, CAPABILITIES_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, CapabilitiesBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // CapabilitiesMember*
  private static boolean CapabilitiesBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!CapabilitiesMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "CapabilitiesBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // CapabilitiesBlock | <<missingBlock>>
  static boolean CapabilitiesBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = CapabilitiesBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "CAPABILITIES">> [<<consumeWithError CapabilitiesName "parser.capabilities.name.not.allowed">>] CapabilitiesBody
  public static boolean CapabilitiesDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, CAPABILITIES_DECLARATION, "<capabilities declaration>");
    r = keyword(b, l + 1, "CAPABILITIES");
    p = r; // pin = 1
    r = r && report_error_(b, CapabilitiesDeclaration_1(b, l + 1));
    r = p && CapabilitiesBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [<<consumeWithError CapabilitiesName "parser.capabilities.name.not.allowed">>]
  private static boolean CapabilitiesDeclaration_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesDeclaration_1")) return false;
    consumeWithError(b, l + 1, PrismaParser::CapabilitiesName, "parser.capabilities.name.not.allowed");
    return true;
  }

  /* ********************************************************** */
  // !'}' (
  //     MixinInclusion
  //     | CapabilityKey
  //     | <<consumeInvalid "parser.invalid.capabilities.member">>
  // )
  static boolean CapabilitiesMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = CapabilitiesMember_0(b, l + 1);
    r = r && CapabilitiesMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean CapabilitiesMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // MixinInclusion
  //     | CapabilityKey
  //     | <<consumeInvalid "parser.invalid.capabilities.member">>
  private static boolean CapabilitiesMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesMember_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion(b, l + 1);
    if (!r) r = CapabilityKey(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.invalid.capabilities.member");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<mixinHeader "CAPABILITIES">> MixinName CapabilitiesBody
  public static boolean CapabilitiesMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<capabilities mixin>");
    r = mixinHeader(b, l + 1, "CAPABILITIES");
    p = r; // pin = 1
    r = r && report_error_(b, MixinName(b, l + 1));
    r = p && CapabilitiesBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // IDENTIFIER &'{'
  static boolean CapabilitiesName(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesName")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    r = r && CapabilitiesName_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // &'{'
  private static boolean CapabilitiesName_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilitiesName_1")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _AND_);
    r = consumeToken(b, LBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // <<capabilityKey>>
  public static boolean CapabilityKey(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "CapabilityKey")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, CAPABILITY_KEY, "<capability key>");
    r = capabilityKey(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // DATASOURCE IDENTIFIER KeyValueBody
  public static boolean DatasourceDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "DatasourceDeclaration")) return false;
    if (!nextTokenIs(b, DATASOURCE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, DATASOURCE_DECLARATION, null);
    r = consumeTokens(b, 1, DATASOURCE, IDENTIFIER);
    p = r; // pin = 1
    r = r && KeyValueBody(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // AnyMixinDeclaration
  //     | ModelDeclaration
  //     | NamespaceDeclaration
  //     | TypeDeclaration
  //     | TypesDeclaration
  //     | CapabilitiesDeclaration
  //     | EnumDeclaration
  //     | ViewDeclaration
  //     | DatasourceDeclaration
  //     | GeneratorDeclaration
  //     | GenericBlockDeclaration
  //     | <<consumeInvalid "parser.unsupported.declaration">>
  static boolean Declaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "Declaration")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = AnyMixinDeclaration(b, l + 1);
    if (!r) r = ModelDeclaration(b, l + 1);
    if (!r) r = NamespaceDeclaration(b, l + 1);
    if (!r) r = TypeDeclaration(b, l + 1);
    if (!r) r = TypesDeclaration(b, l + 1);
    if (!r) r = CapabilitiesDeclaration(b, l + 1);
    if (!r) r = EnumDeclaration(b, l + 1);
    if (!r) r = ViewDeclaration(b, l + 1);
    if (!r) r = DatasourceDeclaration(b, l + 1);
    if (!r) r = GeneratorDeclaration(b, l + 1);
    if (!r) r = GenericBlockDeclaration(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.unsupported.declaration");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // EnumDeclarationBlock | <<missingBlock>>
  static boolean EnumBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = EnumDeclarationBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "ENUM">> [IDENTIFIER (&'{' | <<atLineEnd>>)] EnumBody
  public static boolean EnumDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, ENUM_DECLARATION, "<enum declaration>");
    r = keyword(b, l + 1, "ENUM");
    p = r; // pin = 1
    r = r && report_error_(b, EnumDeclaration_1(b, l + 1));
    r = p && EnumBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [IDENTIFIER (&'{' | <<atLineEnd>>)]
  private static boolean EnumDeclaration_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclaration_1")) return false;
    EnumDeclaration_1_0(b, l + 1);
    return true;
  }

  // IDENTIFIER (&'{' | <<atLineEnd>>)
  private static boolean EnumDeclaration_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclaration_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    r = r && EnumDeclaration_1_0_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // &'{' | <<atLineEnd>>
  private static boolean EnumDeclaration_1_0_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclaration_1_0_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = EnumDeclaration_1_0_1_0(b, l + 1);
    if (!r) r = atLineEnd(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // &'{'
  private static boolean EnumDeclaration_1_0_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclaration_1_0_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _AND_);
    r = consumeToken(b, LBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // '{' EnumMember* '}'
  public static boolean EnumDeclarationBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclarationBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, ENUM_DECLARATION_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, EnumDeclarationBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // EnumMember*
  private static boolean EnumDeclarationBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumDeclarationBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!EnumMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "EnumDeclarationBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // !'}' (
  //     MixinInclusion
  //     | BlockAttribute
  //     | EnumValueDeclaration
  //     | <<consumeInvalid "parser.invalid.block.entry">>
  // )
  static boolean EnumMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = EnumMember_0(b, l + 1);
    r = r && EnumMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean EnumMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // MixinInclusion
  //     | BlockAttribute
  //     | EnumValueDeclaration
  //     | <<consumeInvalid "parser.invalid.block.entry">>
  private static boolean EnumMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumMember_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion(b, l + 1);
    if (!r) r = BlockAttribute(b, l + 1);
    if (!r) r = EnumValueDeclaration(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.invalid.block.entry");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<mixinHeader "ENUM">> MixinName EnumBody
  public static boolean EnumMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<enum mixin>");
    r = mixinHeader(b, l + 1, "ENUM");
    p = r; // pin = 1
    r = r && report_error_(b, MixinName(b, l + 1));
    r = p && EnumBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // IDENTIFIER KeyValueAssignment? FieldAttribute*
  public static boolean EnumValueDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumValueDeclaration")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, ENUM_VALUE_DECLARATION, null);
    r = consumeToken(b, IDENTIFIER);
    p = r; // pin = 1
    r = r && report_error_(b, EnumValueDeclaration_1(b, l + 1));
    r = p && EnumValueDeclaration_2(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // KeyValueAssignment?
  private static boolean EnumValueDeclaration_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumValueDeclaration_1")) return false;
    KeyValueAssignment(b, l + 1);
    return true;
  }

  // FieldAttribute*
  private static boolean EnumValueDeclaration_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "EnumValueDeclaration_2")) return false;
    while (true) {
      int c = current_position_(b);
      if (!FieldAttribute(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "EnumValueDeclaration_2", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // TaggedLiteralExpression
  //     | ObjectLiteralExpression
  //     | FunctionCall
  //     | ArrayExpression
  //     | LiteralExpression
  //     | PathExpression
  public static boolean Expression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "Expression")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _COLLAPSE_, EXPRESSION, "<expression>");
    r = TaggedLiteralExpression(b, l + 1);
    if (!r) r = ObjectLiteralExpression(b, l + 1);
    if (!r) r = FunctionCall(b, l + 1);
    if (!r) r = ArrayExpression(b, l + 1);
    if (!r) r = LiteralExpression(b, l + 1);
    if (!r) r = PathExpression(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // '@' AttributeName AttributeArguments?
  public static boolean FieldAttribute(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldAttribute")) return false;
    if (!nextTokenIs(b, AT)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, FIELD_ATTRIBUTE, null);
    r = consumeToken(b, AT);
    p = r; // pin = 1
    r = r && report_error_(b, AttributeName(b, l + 1));
    r = p && FieldAttribute_2(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // AttributeArguments?
  private static boolean FieldAttribute_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldAttribute_2")) return false;
    AttributeArguments(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // FieldDeclarationBlock | <<missingBlock>>
  static boolean FieldBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = FieldDeclarationBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // IDENTIFIER TypeAnnotation FieldAttribute*
  public static boolean FieldDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldDeclaration")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, FIELD_DECLARATION, null);
    r = consumeToken(b, IDENTIFIER);
    p = r; // pin = 1
    r = r && report_error_(b, TypeAnnotation(b, l + 1));
    r = p && FieldDeclaration_2(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // FieldAttribute*
  private static boolean FieldDeclaration_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldDeclaration_2")) return false;
    while (true) {
      int c = current_position_(b);
      if (!FieldAttribute(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "FieldDeclaration_2", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // '{' FieldMember* '}'
  public static boolean FieldDeclarationBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldDeclarationBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, FIELD_DECLARATION_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, FieldDeclarationBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // FieldMember*
  private static boolean FieldDeclarationBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldDeclarationBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!FieldMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "FieldDeclarationBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // !'}' (
  //     MixinInclusion
  //     | BlockAttribute
  //     | FieldDeclaration
  //     | <<consumeInvalid "parser.invalid.model.member">>
  // )
  static boolean FieldMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = FieldMember_0(b, l + 1);
    r = r && FieldMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean FieldMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // MixinInclusion
  //     | BlockAttribute
  //     | FieldDeclaration
  //     | <<consumeInvalid "parser.invalid.model.member">>
  private static boolean FieldMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldMember_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion(b, l + 1);
    if (!r) r = BlockAttribute(b, l + 1);
    if (!r) r = FieldDeclaration(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.invalid.model.member");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // NullableElementOptionalListType
  //     | NullableElementListType
  //     | UnsupportedOptionalListType
  //     | ListType
  //     | OptionalType
  //     | SingleType
  public static boolean FieldType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FieldType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _COLLAPSE_, FIELD_TYPE, "<field type>");
    r = NullableElementOptionalListType(b, l + 1);
    if (!r) r = NullableElementListType(b, l + 1);
    if (!r) r = UnsupportedOptionalListType(b, l + 1);
    if (!r) r = ListType(b, l + 1);
    if (!r) r = OptionalType(b, l + 1);
    if (!r) r = SingleType(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // PathExpression ArgumentsList
  public static boolean FunctionCall(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "FunctionCall")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = PathExpression(b, l + 1);
    r = r && ArgumentsList(b, l + 1);
    exit_section_(b, m, FUNCTION_CALL, r);
    return r;
  }

  /* ********************************************************** */
  // GENERATOR IDENTIFIER KeyValueBody
  public static boolean GeneratorDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "GeneratorDeclaration")) return false;
    if (!nextTokenIs(b, GENERATOR)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, GENERATOR_DECLARATION, null);
    r = consumeTokens(b, 1, GENERATOR, IDENTIFIER);
    p = r; // pin = 1
    r = r && KeyValueBody(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // <<blockKeyword>> [IDENTIFIER &'{'] KeyValueBody
  public static boolean GenericBlockDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "GenericBlockDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, GENERIC_BLOCK_DECLARATION, "<generic block declaration>");
    r = blockKeyword(b, l + 1);
    p = r; // pin = 1
    r = r && report_error_(b, GenericBlockDeclaration_1(b, l + 1));
    r = p && KeyValueBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [IDENTIFIER &'{']
  private static boolean GenericBlockDeclaration_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "GenericBlockDeclaration_1")) return false;
    GenericBlockDeclaration_1_0(b, l + 1);
    return true;
  }

  // IDENTIFIER &'{'
  private static boolean GenericBlockDeclaration_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "GenericBlockDeclaration_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    r = r && GenericBlockDeclaration_1_0_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // &'{'
  private static boolean GenericBlockDeclaration_1_0_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "GenericBlockDeclaration_1_0_1")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _AND_);
    r = consumeToken(b, LBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // IDENTIFIER KeyValueAssignment?
  public static boolean KeyValue(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValue")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, KEY_VALUE, null);
    r = consumeToken(b, IDENTIFIER);
    p = r; // pin = 1
    r = r && KeyValue_1(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // KeyValueAssignment?
  private static boolean KeyValue_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValue_1")) return false;
    KeyValueAssignment(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // '=' (<<memberLineEnd "parser.value.expected">> | <<withLeftover Expression "parser.unexpected.in.value">> | Expression)
  static boolean KeyValueAssignment(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueAssignment")) return false;
    if (!nextTokenIs(b, EQ)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_);
    r = consumeToken(b, EQ);
    p = r; // pin = 1
    r = r && KeyValueAssignment_1(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // <<memberLineEnd "parser.value.expected">> | <<withLeftover Expression "parser.unexpected.in.value">> | Expression
  private static boolean KeyValueAssignment_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueAssignment_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = memberLineEnd(b, l + 1, "parser.value.expected");
    if (!r) r = withLeftover(b, l + 1, PrismaParser::Expression, "parser.unexpected.in.value");
    if (!r) r = Expression(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // '{' KeyValueMember* '}'
  public static boolean KeyValueBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, KEY_VALUE_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, KeyValueBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // KeyValueMember*
  private static boolean KeyValueBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!KeyValueMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "KeyValueBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // KeyValueBlock | <<missingBlock>>
  static boolean KeyValueBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = KeyValueBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // !'}' (
  //     MixinInclusion
  //     | BlockAttribute
  //     | KeyValue
  //     | <<consumeInvalid "parser.invalid.block.entry">>
  // )
  static boolean KeyValueMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = KeyValueMember_0(b, l + 1);
    r = r && KeyValueMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean KeyValueMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // MixinInclusion
  //     | BlockAttribute
  //     | KeyValue
  //     | <<consumeInvalid "parser.invalid.block.entry">>
  private static boolean KeyValueMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "KeyValueMember_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion(b, l + 1);
    if (!r) r = BlockAttribute(b, l + 1);
    if (!r) r = KeyValue(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.invalid.block.entry");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // TypeReference '[' ']'
  public static boolean ListType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ListType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, LIST_TYPE, "<list type>");
    r = TypeReference(b, l + 1);
    r = r && consumeTokens(b, 0, LBRACKET, RBRACKET);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // StringLiteralExpression | NumericLiteralExpression
  public static boolean LiteralExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "LiteralExpression")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _COLLAPSE_, LITERAL_EXPRESSION, "<literal expression>");
    r = StringLiteralExpression(b, l + 1);
    if (!r) r = NumericLiteralExpression(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // <<blockMixinHeader>> MixinName KeyValueBody
  public static boolean MixinDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<mixin declaration>");
    r = blockMixinHeader(b, l + 1);
    p = r; // pin = 1
    r = r && report_error_(b, MixinName(b, l + 1));
    r = p && KeyValueBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // '+' (!<<isNewLine>> IDENTIFIER <<qualifiedNameTail>> | <<emptyError "parser.mixin.inclusion.name.expected">>)
  public static boolean MixinInclusion(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinInclusion")) return false;
    if (!nextTokenIs(b, PLUS)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, MIXIN_INCLUSION, null);
    r = consumeToken(b, PLUS);
    p = r; // pin = 1
    r = r && MixinInclusion_1(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // !<<isNewLine>> IDENTIFIER <<qualifiedNameTail>> | <<emptyError "parser.mixin.inclusion.name.expected">>
  private static boolean MixinInclusion_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinInclusion_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion_1_0(b, l + 1);
    if (!r) r = emptyError(b, l + 1, "parser.mixin.inclusion.name.expected");
    exit_section_(b, m, null, r);
    return r;
  }

  // !<<isNewLine>> IDENTIFIER <<qualifiedNameTail>>
  private static boolean MixinInclusion_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinInclusion_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinInclusion_1_0_0(b, l + 1);
    r = r && consumeToken(b, IDENTIFIER);
    r = r && qualifiedNameTail(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !<<isNewLine>>
  private static boolean MixinInclusion_1_0_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinInclusion_1_0_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !isNewLine(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // <<atKeyword "MIXIN">> <<blockMixinHeader>> [MixinNameIdentifier] KeyValueBody
  public static boolean MixinMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, MIXIN_DECLARATION, "<mixin mixin>");
    r = atKeyword(b, l + 1, "MIXIN");
    r = r && blockMixinHeader(b, l + 1);
    p = r; // pin = 2
    r = r && report_error_(b, MixinMixin_2(b, l + 1));
    r = p && KeyValueBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [MixinNameIdentifier]
  private static boolean MixinMixin_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinMixin_2")) return false;
    MixinNameIdentifier(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // MixinNameIdentifier | <<emptyError "parser.mixin.name.expected">>
  static boolean MixinName(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinName")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinNameIdentifier(b, l + 1);
    if (!r) r = emptyError(b, l + 1, "parser.mixin.name.expected");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // (!<<isNewLine>> | &(IDENTIFIER '{')) IDENTIFIER
  static boolean MixinNameIdentifier(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinNameIdentifier")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinNameIdentifier_0(b, l + 1);
    r = r && consumeToken(b, IDENTIFIER);
    exit_section_(b, m, null, r);
    return r;
  }

  // !<<isNewLine>> | &(IDENTIFIER '{')
  private static boolean MixinNameIdentifier_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinNameIdentifier_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = MixinNameIdentifier_0_0(b, l + 1);
    if (!r) r = MixinNameIdentifier_0_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !<<isNewLine>>
  private static boolean MixinNameIdentifier_0_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinNameIdentifier_0_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !isNewLine(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // &(IDENTIFIER '{')
  private static boolean MixinNameIdentifier_0_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinNameIdentifier_0_1")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _AND_);
    r = MixinNameIdentifier_0_1_0(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // IDENTIFIER '{'
  private static boolean MixinNameIdentifier_0_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "MixinNameIdentifier_0_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeTokens(b, 0, IDENTIFIER, LBRACE);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "MODEL">> IDENTIFIER FieldBody
  public static boolean ModelDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ModelDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, MODEL_DECLARATION, "<model declaration>");
    r = keyword(b, l + 1, "MODEL");
    p = r; // pin = 1
    r = r && report_error_(b, consumeToken(b, IDENTIFIER));
    r = p && FieldBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // <<mixinHeader "MODEL">> MixinName FieldBody
  public static boolean ModelMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ModelMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<model mixin>");
    r = mixinHeader(b, l + 1, "MODEL");
    p = r; // pin = 1
    r = r && report_error_(b, MixinName(b, l + 1));
    r = p && FieldBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // IDENTIFIER ':' (<<memberLineEnd "parser.value.expected">> | Expression)
  public static boolean NamedArgument(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamedArgument")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, NAMED_ARGUMENT, null);
    r = consumeTokens(b, 2, IDENTIFIER, COLON);
    p = r; // pin = 2
    r = r && NamedArgument_2(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // <<memberLineEnd "parser.value.expected">> | Expression
  private static boolean NamedArgument_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamedArgument_2")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = memberLineEnd(b, l + 1, "parser.value.expected");
    if (!r) r = Expression(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // '{' NamespaceMember* '}'
  public static boolean NamespaceBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, NAMESPACE_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, NamespaceBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // NamespaceMember*
  private static boolean NamespaceBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!NamespaceMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "NamespaceBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // NamespaceBlock | <<missingBlock>>
  static boolean NamespaceBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = NamespaceBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "NAMESPACE">> NamespaceName NamespaceBody
  public static boolean NamespaceDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, NAMESPACE_DECLARATION, "<namespace declaration>");
    r = keyword(b, l + 1, "NAMESPACE");
    p = r; // pin = 1
    r = r && report_error_(b, NamespaceName(b, l + 1));
    r = p && NamespaceBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // !'}' (AnyMixinDeclaration | NestedNamespace | NestedTypes | NestedCapabilities | Declaration)
  static boolean NamespaceMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = NamespaceMember_0(b, l + 1);
    r = r && NamespaceMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean NamespaceMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // AnyMixinDeclaration | NestedNamespace | NestedTypes | NestedCapabilities | Declaration
  private static boolean NamespaceMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceMember_1")) return false;
    boolean r;
    r = AnyMixinDeclaration(b, l + 1);
    if (!r) r = NestedNamespace(b, l + 1);
    if (!r) r = NestedTypes(b, l + 1);
    if (!r) r = NestedCapabilities(b, l + 1);
    if (!r) r = Declaration(b, l + 1);
    return r;
  }

  /* ********************************************************** */
  // <<mixinHeader "NAMESPACE">> [MixinNameIdentifier] NamespaceBody
  public static boolean NamespaceMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<namespace mixin>");
    r = mixinHeader(b, l + 1, "NAMESPACE");
    p = r; // pin = 1
    r = r && report_error_(b, NamespaceMixin_1(b, l + 1));
    r = p && NamespaceBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [MixinNameIdentifier]
  private static boolean NamespaceMixin_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceMixin_1")) return false;
    MixinNameIdentifier(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // [<<atText "__unspecified__">> <<emptyError "parser.reserved.namespace">>] IDENTIFIER
  static boolean NamespaceName(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceName")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = NamespaceName_0(b, l + 1);
    r = r && consumeToken(b, IDENTIFIER);
    exit_section_(b, m, null, r);
    return r;
  }

  // [<<atText "__unspecified__">> <<emptyError "parser.reserved.namespace">>]
  private static boolean NamespaceName_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceName_0")) return false;
    NamespaceName_0_0(b, l + 1);
    return true;
  }

  // <<atText "__unspecified__">> <<emptyError "parser.reserved.namespace">>
  private static boolean NamespaceName_0_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NamespaceName_0_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atText(b, l + 1, "__unspecified__");
    r = r && emptyError(b, l + 1, "parser.reserved.namespace");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<atKeyword "CAPABILITIES">> <<emptyError "parser.capabilities.in.namespace">> CapabilitiesDeclaration
  static boolean NestedCapabilities(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NestedCapabilities")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atKeyword(b, l + 1, "CAPABILITIES");
    r = r && emptyError(b, l + 1, "parser.capabilities.in.namespace");
    r = r && CapabilitiesDeclaration(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<atKeyword "NAMESPACE">> <<emptyError "parser.nested.namespace">> NestedNamespaceDeclaration
  static boolean NestedNamespace(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NestedNamespace")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atKeyword(b, l + 1, "NAMESPACE");
    r = r && emptyError(b, l + 1, "parser.nested.namespace");
    r = r && NestedNamespaceDeclaration(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "NAMESPACE">> IDENTIFIER NamespaceBody
  public static boolean NestedNamespaceDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NestedNamespaceDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, NAMESPACE_DECLARATION, "<nested namespace declaration>");
    r = keyword(b, l + 1, "NAMESPACE");
    p = r; // pin = 1
    r = r && report_error_(b, consumeToken(b, IDENTIFIER));
    r = p && NamespaceBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // <<atKeyword "TYPES">> <<emptyError "parser.types.in.namespace">> TypesDeclaration
  static boolean NestedTypes(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NestedTypes")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atKeyword(b, l + 1, "TYPES");
    r = r && emptyError(b, l + 1, "parser.types.in.namespace");
    r = r && TypesDeclaration(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // TypeReference '?' '[' ']'
  public static boolean NullableElementListType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NullableElementListType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, NULLABLE_ELEMENT_LIST_TYPE, "<nullable element list type>");
    r = TypeReference(b, l + 1);
    r = r && consumeTokens(b, 0, QUEST, LBRACKET, RBRACKET);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // TypeReference '?' '[' ']' '?'
  public static boolean NullableElementOptionalListType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NullableElementOptionalListType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, NULLABLE_ELEMENT_OPTIONAL_LIST_TYPE, "<nullable element optional list type>");
    r = TypeReference(b, l + 1);
    r = r && consumeTokens(b, 0, QUEST, LBRACKET, RBRACKET, QUEST);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // NUMERIC_LITERAL
  public static boolean NumericLiteralExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "NumericLiteralExpression")) return false;
    if (!nextTokenIs(b, NUMERIC_LITERAL)) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, NUMERIC_LITERAL);
    exit_section_(b, m, NUMERIC_LITERAL_EXPRESSION, r);
    return r;
  }

  /* ********************************************************** */
  // (IDENTIFIER | ObjectFieldStringKey) ':' Expression
  public static boolean ObjectField(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectField")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, OBJECT_FIELD, "<object field>");
    r = ObjectField_0(b, l + 1);
    p = r; // pin = 1
    r = r && report_error_(b, consumeToken(b, COLON));
    r = p && Expression(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // IDENTIFIER | ObjectFieldStringKey
  private static boolean ObjectField_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectField_0")) return false;
    boolean r;
    r = consumeToken(b, IDENTIFIER);
    if (!r) r = ObjectFieldStringKey(b, l + 1);
    return r;
  }

  /* ********************************************************** */
  // [<<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>] UnterminatedString STRING_LITERAL
  static boolean ObjectFieldStringKey(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectFieldStringKey")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = ObjectFieldStringKey_0(b, l + 1);
    r = r && UnterminatedString(b, l + 1);
    r = r && consumeToken(b, STRING_LITERAL);
    exit_section_(b, m, null, r);
    return r;
  }

  // [<<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>]
  private static boolean ObjectFieldStringKey_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectFieldStringKey_0")) return false;
    ObjectFieldStringKey_0_0(b, l + 1);
    return true;
  }

  // <<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>
  private static boolean ObjectFieldStringKey_0_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectFieldStringKey_0_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atBacktickString(b, l + 1);
    r = r && emptyError(b, l + 1, "parser.backtick.requires.tag");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // ObjectField [',' | <<missingCommaBeforeKey>>]
  static boolean ObjectLiteralEntry(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectLiteralEntry")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = ObjectField(b, l + 1);
    r = r && ObjectLiteralEntry_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // [',' | <<missingCommaBeforeKey>>]
  private static boolean ObjectLiteralEntry_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectLiteralEntry_1")) return false;
    ObjectLiteralEntry_1_0(b, l + 1);
    return true;
  }

  // ',' | <<missingCommaBeforeKey>>
  private static boolean ObjectLiteralEntry_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectLiteralEntry_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, COMMA);
    if (!r) r = missingCommaBeforeKey(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // '{' ObjectLiteralEntry* '}'
  public static boolean ObjectLiteralExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectLiteralExpression")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, OBJECT_LITERAL_EXPRESSION, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, ObjectLiteralExpression_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // ObjectLiteralEntry*
  private static boolean ObjectLiteralExpression_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ObjectLiteralExpression_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!ObjectLiteralEntry(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "ObjectLiteralExpression_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // TypeReference '?'
  public static boolean OptionalType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "OptionalType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, OPTIONAL_TYPE, "<optional type>");
    r = TypeReference(b, l + 1);
    r = r && consumeToken(b, QUEST);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // IDENTIFIER
  public static boolean Path(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "Path")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    exit_section_(b, m, PATH_EXPRESSION, r);
    return r;
  }

  /* ********************************************************** */
  // Path PathMemberAccess*
  public static boolean PathExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "PathExpression")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r;
    Marker m = enter_section_(b, l, _COLLAPSE_, PATH_EXPRESSION, null);
    r = Path(b, l + 1);
    r = r && PathExpression_1(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // PathMemberAccess*
  private static boolean PathExpression_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "PathExpression_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!PathMemberAccess(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "PathExpression_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // !<<isNewLine>> '.' <<pathMemberName>>
  public static boolean PathMemberAccess(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "PathMemberAccess")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _LEFT_, PATH_EXPRESSION, "<path member access>");
    r = PathMemberAccess_0(b, l + 1);
    r = r && consumeToken(b, DOT);
    r = r && pathMemberName(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // !<<isNewLine>>
  private static boolean PathMemberAccess_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "PathMemberAccess_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !isNewLine(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // <<lineBoundDeclaration Declaration>>*
  static boolean Schema(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "Schema")) return false;
    while (true) {
      int c = current_position_(b);
      if (!lineBoundDeclaration(b, l + 1, PrismaParser::Declaration)) break;
      if (!empty_element_parsed_guard_(b, "Schema", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // TypeReference
  public static boolean SingleType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "SingleType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, SINGLE_TYPE, "<single type>");
    r = TypeReference(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // [<<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>] UnterminatedString STRING_LITERAL
  public static boolean StringLiteralExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "StringLiteralExpression")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, STRING_LITERAL_EXPRESSION, "<string literal expression>");
    r = StringLiteralExpression_0(b, l + 1);
    r = r && UnterminatedString(b, l + 1);
    r = r && consumeToken(b, STRING_LITERAL);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // [<<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>]
  private static boolean StringLiteralExpression_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "StringLiteralExpression_0")) return false;
    StringLiteralExpression_0_0(b, l + 1);
    return true;
  }

  // <<atBacktickString>> <<emptyError "parser.backtick.requires.tag">>
  private static boolean StringLiteralExpression_0_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "StringLiteralExpression_0_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atBacktickString(b, l + 1);
    r = r && emptyError(b, l + 1, "parser.backtick.requires.tag");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // IDENTIFIER ('.' IDENTIFIER)? UnterminatedString STRING_LITERAL
  public static boolean TaggedLiteralExpression(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TaggedLiteralExpression")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    r = r && TaggedLiteralExpression_1(b, l + 1);
    r = r && UnterminatedString(b, l + 1);
    r = r && consumeToken(b, STRING_LITERAL);
    exit_section_(b, m, TAGGED_LITERAL_EXPRESSION, r);
    return r;
  }

  // ('.' IDENTIFIER)?
  private static boolean TaggedLiteralExpression_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TaggedLiteralExpression_1")) return false;
    TaggedLiteralExpression_1_0(b, l + 1);
    return true;
  }

  // '.' IDENTIFIER
  private static boolean TaggedLiteralExpression_1_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TaggedLiteralExpression_1_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeTokens(b, 0, DOT, IDENTIFIER);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // IDENTIFIER ('=' | <<emptyError "parser.expected.eq">>) TypeAnnotation? FieldAttribute*
  public static boolean TypeAlias(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAlias")) return false;
    if (!nextTokenIs(b, IDENTIFIER)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, TYPE_ALIAS, null);
    r = consumeToken(b, IDENTIFIER);
    p = r; // pin = 1
    r = r && report_error_(b, TypeAlias_1(b, l + 1));
    r = p && report_error_(b, TypeAlias_2(b, l + 1)) && r;
    r = p && TypeAlias_3(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // '=' | <<emptyError "parser.expected.eq">>
  private static boolean TypeAlias_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAlias_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, EQ);
    if (!r) r = emptyError(b, l + 1, "parser.expected.eq");
    exit_section_(b, m, null, r);
    return r;
  }

  // TypeAnnotation?
  private static boolean TypeAlias_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAlias_2")) return false;
    TypeAnnotation(b, l + 1);
    return true;
  }

  // FieldAttribute*
  private static boolean TypeAlias_3(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAlias_3")) return false;
    while (true) {
      int c = current_position_(b);
      if (!FieldAttribute(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "TypeAlias_3", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // <<memberLineEnd "parser.field.type.expected">> | FieldType <<consumeWithError '?' "parser.unexpected.question">>*
  static boolean TypeAnnotation(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAnnotation")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = memberLineEnd(b, l + 1, "parser.field.type.expected");
    if (!r) r = TypeAnnotation_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // FieldType <<consumeWithError '?' "parser.unexpected.question">>*
  private static boolean TypeAnnotation_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAnnotation_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = FieldType(b, l + 1);
    r = r && TypeAnnotation_1_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // <<consumeWithError '?' "parser.unexpected.question">>*
  private static boolean TypeAnnotation_1_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeAnnotation_1_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!consumeWithError(b, l + 1, QUEST_parser_, "parser.unexpected.question")) break;
      if (!empty_element_parsed_guard_(b, "TypeAnnotation_1_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // <<withLeftover ArgumentsList "parser.unexpected.in.type.arguments">> | ArgumentsList
  static boolean TypeArguments(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeArguments")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = withLeftover(b, l + 1, PrismaParser::ArgumentsList, "parser.unexpected.in.type.arguments");
    if (!r) r = ArgumentsList(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "TYPE">> IDENTIFIER FieldBody
  public static boolean TypeDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, TYPE_DECLARATION, "<type declaration>");
    r = keyword(b, l + 1, "TYPE");
    p = r; // pin = 1
    r = r && report_error_(b, consumeToken(b, IDENTIFIER));
    r = p && FieldBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // <<mixinHeader "TYPE">> MixinName FieldBody
  public static boolean TypeMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<type mixin>");
    r = mixinHeader(b, l + 1, "TYPE");
    p = r; // pin = 1
    r = r && report_error_(b, MixinName(b, l + 1));
    r = p && FieldBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // UnsupportedType | IDENTIFIER <<qualifiedNameTail>> TypeArguments?
  public static boolean TypeReference(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeReference")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, TYPE_REFERENCE, "<type reference>");
    r = UnsupportedType(b, l + 1);
    if (!r) r = TypeReference_1(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // IDENTIFIER <<qualifiedNameTail>> TypeArguments?
  private static boolean TypeReference_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeReference_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, IDENTIFIER);
    r = r && qualifiedNameTail(b, l + 1);
    r = r && TypeReference_1_2(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // TypeArguments?
  private static boolean TypeReference_1_2(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypeReference_1_2")) return false;
    TypeArguments(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // '{' TypesMember* '}'
  public static boolean TypesBlock(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesBlock")) return false;
    if (!nextTokenIs(b, LBRACE)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, TYPES_BLOCK, null);
    r = consumeToken(b, LBRACE);
    p = r; // pin = 1
    r = r && report_error_(b, TypesBlock_1(b, l + 1));
    r = p && consumeToken(b, RBRACE) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // TypesMember*
  private static boolean TypesBlock_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesBlock_1")) return false;
    while (true) {
      int c = current_position_(b);
      if (!TypesMember(b, l + 1)) break;
      if (!empty_element_parsed_guard_(b, "TypesBlock_1", c)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // TypesBlock | <<missingBlock>>
  static boolean TypesBody(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesBody")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = TypesBlock(b, l + 1);
    if (!r) r = missingBlock(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<keyword "TYPES">> TypesBody
  public static boolean TypesDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesDeclaration")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, TYPES_DECLARATION, "<types declaration>");
    r = keyword(b, l + 1, "TYPES");
    p = r; // pin = 1
    r = r && TypesBody(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  /* ********************************************************** */
  // !'}' (
  //     TypeAlias
  //     | <<consumeInvalid "parser.invalid.types.member">>
  // )
  static boolean TypesMember(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesMember")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = TypesMember_0(b, l + 1);
    r = r && TypesMember_1(b, l + 1);
    exit_section_(b, m, null, r);
    return r;
  }

  // !'}'
  private static boolean TypesMember_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesMember_0")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NOT_);
    r = !consumeToken(b, RBRACE);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  // TypeAlias
  //     | <<consumeInvalid "parser.invalid.types.member">>
  private static boolean TypesMember_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesMember_1")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = TypeAlias(b, l + 1);
    if (!r) r = consumeInvalid(b, l + 1, "parser.invalid.types.member");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // <<mixinHeader "TYPES">> [MixinNameIdentifier] TypesBody
  public static boolean TypesMixin(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesMixin")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _COLLAPSE_, MIXIN_DECLARATION, "<types mixin>");
    r = mixinHeader(b, l + 1, "TYPES");
    p = r; // pin = 1
    r = r && report_error_(b, TypesMixin_1(b, l + 1));
    r = p && TypesBody(b, l + 1) && r;
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // [MixinNameIdentifier]
  private static boolean TypesMixin_1(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "TypesMixin_1")) return false;
    MixinNameIdentifier(b, l + 1);
    return true;
  }

  /* ********************************************************** */
  // TypeReference '[' ']' '?'
  public static boolean UnsupportedOptionalListType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "UnsupportedOptionalListType")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, UNSUPPORTED_OPTIONAL_LIST_TYPE, "<unsupported optional list type>");
    r = TypeReference(b, l + 1);
    r = r && consumeTokens(b, 0, LBRACKET, RBRACKET, QUEST);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // (UNSUPPORTED | <<keyword "UNSUPPORTED">>) '(' STRING_LITERAL ')'
  public static boolean UnsupportedType(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "UnsupportedType")) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, UNSUPPORTED_TYPE, "<unsupported type>");
    r = UnsupportedType_0(b, l + 1);
    p = r; // pin = 1
    r = r && report_error_(b, consumeTokens(b, -1, LPAREN, STRING_LITERAL, RPAREN));
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  // UNSUPPORTED | <<keyword "UNSUPPORTED">>
  private static boolean UnsupportedType_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "UnsupportedType_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = consumeToken(b, UNSUPPORTED);
    if (!r) r = keyword(b, l + 1, "UNSUPPORTED");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // [<<atUnterminatedString>> <<emptyError "parser.unterminated.string">>]
  static boolean UnterminatedString(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "UnterminatedString")) return false;
    UnterminatedString_0(b, l + 1);
    return true;
  }

  // <<atUnterminatedString>> <<emptyError "parser.unterminated.string">>
  private static boolean UnterminatedString_0(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "UnterminatedString_0")) return false;
    boolean r;
    Marker m = enter_section_(b);
    r = atUnterminatedString(b, l + 1);
    r = r && emptyError(b, l + 1, "parser.unterminated.string");
    exit_section_(b, m, null, r);
    return r;
  }

  /* ********************************************************** */
  // Expression
  public static boolean ValueArgument(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ValueArgument")) return false;
    boolean r;
    Marker m = enter_section_(b, l, _NONE_, VALUE_ARGUMENT, "<value argument>");
    r = Expression(b, l + 1);
    exit_section_(b, l, m, r, false, null);
    return r;
  }

  /* ********************************************************** */
  // VIEW IDENTIFIER FieldBody
  public static boolean ViewDeclaration(PsiBuilder b, int l) {
    if (!recursion_guard_(b, l, "ViewDeclaration")) return false;
    if (!nextTokenIs(b, VIEW)) return false;
    boolean r, p;
    Marker m = enter_section_(b, l, _NONE_, VIEW_DECLARATION, null);
    r = consumeTokens(b, 1, VIEW, IDENTIFIER);
    p = r; // pin = 1
    r = r && FieldBody(b, l + 1);
    exit_section_(b, l, m, r, p, null);
    return r || p;
  }

  static final Parser QUEST_parser_ = (b, l) -> consumeToken(b, QUEST);
}
