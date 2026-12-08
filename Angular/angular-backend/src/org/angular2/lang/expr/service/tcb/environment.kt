package org.angular2.lang.expr.service.tcb

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.javascript.typeEngine.getTypeofTSType
import com.intellij.lang.ecmascript6.actions.JSImportDescriptorBuilder
import com.intellij.lang.ecmascript6.psi.ES6ImportExportSpecifier.ImportExportSpecifierKind
import com.intellij.lang.ecmascript6.psi.ES6ImportSpecifier
import com.intellij.lang.ecmascript6.psi.impl.ES6CreateImportUtil
import com.intellij.lang.ecmascript6.psi.impl.ES6ImportPsiUtil
import com.intellij.lang.ecmascript6.resolve.ES6ImportHandler
import com.intellij.lang.ecmascript6.resolve.JSFileReferencesUtil
import com.intellij.lang.javascript.buildTools.npm.PackageJsonUtil
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider.withTypeEvaluationLocation
import com.intellij.lang.javascript.library.JSCorePredefinedLibrariesProviderSupport.Companion.instance
import com.intellij.lang.javascript.modules.JSImportPlaceInfo
import com.intellij.lang.javascript.modules.JSModuleDescriptorFactory
import com.intellij.lang.javascript.modules.JSModuleNameInfo
import com.intellij.lang.javascript.modules.NodeModuleUtil
import com.intellij.lang.javascript.modules.imports.JSImportDescriptor
import com.intellij.lang.javascript.modules.imports.JSSimpleImportDescriptor
import com.intellij.lang.javascript.psi.JSRecursiveWalkingElementVisitor
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.lang.javascript.psi.ecma6.TypeScriptSingleType
import com.intellij.lang.javascript.psi.ecma6.TypeScriptType
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil
import com.intellij.lang.javascript.psi.types.JSAliasTypeImpl
import com.intellij.lang.javascript.psi.types.JSTypeImpl
import com.intellij.lang.typescript.lsp.getTsGoCommandLine
import com.intellij.lang.typescript.lsp.getTypeScriptGoPackageInfo
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.psi.util.PsiUtilCore
import com.intellij.util.SmartList
import com.intellij.util.containers.sequenceOfNotNull
import org.angular2.codeInsight.Angular2HighlightingUtils.TextAttributesKind
import org.angular2.codeInsight.Angular2HighlightingUtils.TextAttributesKind.NG_PIPE
import org.angular2.codeInsight.Angular2HighlightingUtils.withColor
import org.angular2.codeInsight.config.Angular2TypeCheckingConfig
import org.angular2.entities.Angular2ClassBasedDirective
import org.angular2.entities.Angular2ClassBasedEntity
import org.angular2.entities.Angular2Directive
import org.angular2.entities.Angular2EntityUtils.NG_ACCEPT_INPUT_TYPE_PREFIX
import org.angular2.entities.Angular2Pipe
import org.angular2.inspections.quickfixes.Angular2FixesFactory
import org.angular2.lang.Angular2Bundle
import org.angular2.lang.expr.psi.Angular2PipeExpression
import org.angular2.lang.expr.psi.Angular2PipeReferenceExpression
import org.angular2.lang.expr.service.tcb.Angular2TemplateTranspiler.DiagnosticKind
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.cancellation.CancellationException


internal class Environment(
  val config: Angular2TypeCheckingConfig,
  val file: PsiFile,
) : Angular2TemplateTranspiler.FileContext {

  private val importCache = ConcurrentHashMap<PsiElement, String>()
  private val packageImport2name = ConcurrentHashMap<ImportInfo, String>()
  private val dir2ctor = ConcurrentHashMap<Angular2Directive, String>()
  private val pipe2ctor = ConcurrentHashMap<Angular2Pipe, String>()

  private val nextImportNameId = AtomicInteger(1)
  private val nextDirNameId = AtomicInteger(1)
  private val nextPipeNameId = AtomicInteger(1)

  /**
   * Generate a `Expression` that references the given node.
   *
   * This may involve importing the node into the file if it's not declared there already.
   */
  fun reference(ref: TypeScriptClass): Expression =
    Expression(reference(ref, ImportExportSpecifierKind.IMPORT))

  fun referenceExternalType(packageName: String, symbol: String, sourceElement: PsiNameIdentifierOwner? = null): Expression =
    Expression {
      append(getModuleImportName(packageName, false, ImportExportSpecifierKind.IMPORT) + ".")
      if (sourceElement != null) {
        withSourceFile(sourceElement.containingFile) {
          append(symbol, originalRange = sourceElement.nameIdentifier?.textRange)
        }
      }
      else {
        append(symbol)
      }
    }

  fun referenceExternalSymbol(moduleName: String, name: String): Expression =
    Expression(getModuleImportName(moduleName, false, ImportExportSpecifierKind.IMPORT) + "." + name)

  private fun referenceExternalType(extRef: R3Identifiers.ExternalReference): Expression =
    referenceExternalType(extRef.moduleName, extRef.name)

  fun referenceType(dirTypeRef: JSType): Expression {
    val substitutedType = dirTypeRef
      .let { it as? JSAliasTypeImpl ?: it.substitute() }
      .let { (it as? JSAliasTypeImpl)?.alias ?: it }
    if (substitutedType.sourceElement != null) {
      val typeScriptType = substitutedType as? TypeScriptType
                           ?: substitutedType.sourceElement as? TypeScriptType
      if (typeScriptType is TypeScriptType) {
        return typeScriptType.toExpression()
      }
      else if (substitutedType is JSTypeImpl) {
        val sourceElement = substitutedType.source.sourceElement
        if (sourceElement is PsiNameIdentifierOwner) {
          val importDescriptor = if (!JSResolveUtil.isFromPredefinedFile(sourceElement.containingFile))
            JSImportDescriptorBuilder(file)
              .createDescriptor(substitutedType.typeText, sourceElement, JSImportPlaceInfo.ImportContext.SIMPLE)
          else
            null
          return importDescriptor
                   ?.takeIf { descriptor -> descriptor.moduleName.let { it != "typescript" && !it.startsWith("typescript/") } }
                   ?.exportedName
                   ?.let { referenceExternalType(importDescriptor.moduleName, it, sourceElement) }
                 ?: Expression {
                   withSourceFile(sourceElement.containingFile) {
                     append(substitutedType.getTypeText(JSType.TypeTextFormat.CODE),
                            originalRange = sourceElement.nameIdentifier?.textRange)
                   }
                 }
        }
      }
    }
    // TODO detect stuff to import
    return Expression(substitutedType.getTypeText(JSType.TypeTextFormat.CODE))
  }

  /**
   * The import resolution can wait for the build of the import graph, so it runs outside of [importCache].
   * Two threads can compute the same reference, and both get the same name.
   */
  private fun reference(element: JSQualifiedNamedElement, kind: ImportExportSpecifierKind): String {
    importCache[element]?.let { return it }
    val reference = computeReference(element, kind)
    return importCache.putIfAbsent(element, reference) ?: reference
  }

  private fun computeReference(element: JSQualifiedNamedElement, kind: ImportExportSpecifierKind): String {
    if (element.containingFile == file || isBuiltIn(element)) {
      return element.qualifiedName ?: element.name
             ?: throw IllegalStateException("Cannot import element ${element} from file ${element.containingFile.virtualFile} because it has no name. Element contents: ${element.text}")
    }
    try {
      val importDescriptor =
        ES6CreateImportUtil.getImportDescriptor(
          null, element, element.containingFile.virtualFile, file, true)
        ?: createRelativeImportDescriptor(element, element.containingFile.virtualFile, file)
        ?: throw IllegalStateException("Cannot import class ${element.qualifiedName ?: element.name} from file ${element.containingFile.virtualFile} to file ${file.virtualFile}")
      assert(importDescriptor.importType.let {
        !it.isBare && !it.isComposite && !it.isNamespace && !it.isBindingAll && !it.isTypeScriptRequire
      }) {
        importDescriptor.importType
      }
      assert(importDescriptor.importType.let {
        it.isES6 && (it.isSpecifier || it.isDefault)
      }) {
        importDescriptor.importType
      }

      val importName = getModuleImportName(importDescriptor.moduleName, importDescriptor.importType.isDefault, kind)
      if (importDescriptor.importType.isDefault) {
        return importName
      }
      else {
        return importName + "." + importDescriptor.effectiveName
      }
    }
    catch (e: CancellationException) {
      throw e
    }
    catch (e: Exception) {
      thisLogger().error(e)
      return "__unresolved_import." + (element.qualifiedName ?: element.name!!)
    }
  }

  private fun isBuiltIn(element: PsiElement) =
    element.containingFile.let { JSResolveUtil.isFromPredefinedFile(it) }
    || PsiUtilCore.getVirtualFile(element.containingFile)?.let {
      instance.isCoreLibraryFile(it) || isFromTypeScriptPackage(it)
    } != false

  private fun isFromTypeScriptPackage(file: VirtualFile): Boolean =
    PackageJsonUtil.findUpPackageJson(file)
      ?.let { NodeModuleUtil.inferNodeModulePackageName(it) } == "typescript"
    || getTypeScriptGoPackageInfo(file.path) != null

  private fun getModuleImportName(
    moduleName: String,
    isDefault: Boolean,
    kind: ImportExportSpecifierKind,
  ): String {
    val importInfo = ImportInfo(moduleName, isDefault, kind)
    return packageImport2name.computeIfAbsent(importInfo) { "_i" + nextImportNameId.getAndIncrement() }
  }

  private fun createRelativeImportDescriptor(
    element: JSQualifiedNamedElement,
    elementFile: VirtualFile,
    place: PsiFile,
  ): JSImportDescriptor? {
    val placeFile = place.virtualFile ?: return null
    val elementName = element.name ?: return null

    // Compute relative path from place file to element file
    var relativePath = VfsUtilCore.findRelativePath(placeFile, elementFile, '/')
                       ?: return null

    // Ensure the path starts with "./" or "../"
    if (!relativePath.startsWith(".")) {
      relativePath = if (relativePath.startsWith("/")) ".$relativePath" else "./$relativePath"
    }

    // Create module descriptor using the relative path
    val moduleDescriptor = JSModuleDescriptorFactory.createModuleDescriptor(
      relativePath, elementFile, elementFile, place,
      JSFileReferencesUtil.IMPLICIT_EXTENSIONS, JSModuleNameInfo.ExtensionSettings.DEFAULT
    )

    // Determine import type based on whether the element is a default export
    val importType = if (ES6ImportHandler.isExportedWithDefault(element)) {
      ES6ImportPsiUtil.ImportExportType.DEFAULT
    }
    else {
      ES6ImportPsiUtil.ImportExportType.SPECIFIER
    }

    // Create import info for the element
    val importInfo = ES6ImportPsiUtil.CreateImportExportInfo(elementName, importType)

    return JSSimpleImportDescriptor(moduleDescriptor, importInfo)
  }

  fun isExplicitlyDeferred(directive: TmplDirectiveMetadata): Boolean {
    // TODO support blocks
    return false
  }

  fun typeCtorFor(dir: TmplDirectiveMetadata): Expression {
    val name = dir2ctor.computeIfAbsent(dir.directive) {
      "_ctor" + nextDirNameId.getAndIncrement()
    }
    return Expression(name)
  }

  fun pipeInst(pipeInfo: Angular2Pipe): Expression {
    val name = pipe2ctor.computeIfAbsent(pipeInfo) {
      "_pipe" + nextPipeNameId.getAndIncrement()
    }
    return Expression(name)
  }

  fun canReferenceType(ref: TypeScriptSingleType): Boolean {
    return true
  }

  override fun getCommonCode(): String = Expression {
    statements {
      val pipeStatements = getPipeStatements()
      val directiveStatements = getDirectiveStatements()
      getImportStatements().takeIf { it.isNotEmpty() }?.let {
        appendStatement { append("/* Imports */") }
        it.forEach(::appendStatement)
      }
      pipeStatements.takeIf { it.isNotEmpty() }?.let {
        appendStatement { append("/* Pipes */") }
        it.forEach(::appendStatement)
      }
      directiveStatements.takeIf { it.isNotEmpty() }?.let {
        appendStatement { append("/* Directives */") }
        it.forEach(::appendStatement)
      }
    }
  }.toString()

  private fun getImportStatements(): List<Statement> =
    packageImport2name.entries.asSequence().sortedBy { it.value }.map { (importInfo, varName) ->
      Statement {
        when (importInfo.kind) {
          ImportExportSpecifierKind.IMPORT -> append("import ")
          ImportExportSpecifierKind.IMPORT_TYPE -> append("import type ")
          ImportExportSpecifierKind.IMPORT_TYPEOF -> append("import typeof ")
          else -> throw IllegalStateException(importInfo.kind.toString())
        }
        if (importInfo.isDefault) {
          append(varName)
        }
        else {
          append("* as $varName")
        }
        append(" from \"${importInfo.packageName}\";")
      }
    }.toList()

  private fun getPipeStatements(): List<Statement> =
    pipe2ctor.entries.asSequence().sortedBy { it.value }.map { (pipe, name) ->
      tsDeclareVariable(Identifier(name, pipe.getName()), Expression {
        (pipe as? Angular2ClassBasedEntity)?.typeScriptClass
          ?.let { append(reference(it)) }
        ?: append("any")
      })
    }.toList()


  // Sync with packages/compiler-cli/src/ngtsc/typecheck/src/type_constructor.ts
  private fun getDirectiveStatements(): List<Statement> =
    dir2ctor.entries.asSequence().sortedBy { it.value }.map { (directive, name) ->
      val cls = (directive as? Angular2ClassBasedDirective)?.typeScriptClass?.takeIf { it.typeParameters.isNotEmpty() }
                ?: return@map Statement { append("const ${name} = null! as () => any;") }
      val typeName = reference(cls)
      return@map Statement {
        // const _ctor1: <T = any>(init: Pick<TestIf<T>, "ngIf" | "ngIfThen">) => TestIf<T> = null!;
        append("const ${name}: <")
        cls.typeParameters.forEachIndexed { index, typeScriptTypeParameter ->
          if (index > 0) {
            append(", ")
          }
          append(typeScriptTypeParameter.name ?: return@forEachIndexed)
          typeScriptTypeParameter.typeConstraint?.let { append(" extends ").append(it.toExpression()) }
          typeScriptTypeParameter.default.let {
            if (it == null)
              append(" = any")
            else
              append(" = ").append(it.toExpression())
          }
        }
        append(">(init: ")

        val directiveType = Expression {
          append("$typeName<")
          cls.typeParameters.forEachIndexed { index, typeScriptTypeParameter ->
            if (index > 0) {
              append(", ")
            }
            append(typeScriptTypeParameter.name ?: "?")
          }
          append(">")
        }

        val classType = withTypeEvaluationLocation(cls) { cls.getTypeofTSType() }
        val coercedInputs = directive.bindings.inputs
          .mapNotNullTo(LinkedHashSet()) { input ->
            input.fieldName?.takeIf { classType?.getProperty(NG_ACCEPT_INPUT_TYPE_PREFIX + it) != null }
          }

        val plainInputs = mutableListOf<String>()
        val signalInputs = mutableListOf<String>()

        directive.bindings.inputs
          .asSequence()
          .mapNotNull { Pair(it.fieldName ?: return@mapNotNull null, it) }
          .filter { (name, _) -> !coercedInputs.contains(name) }
          .distinctBy { (name, _) -> name }
          .forEach { (name, property) ->
            if (property.isSignalProperty) {
              signalInputs.add(name)
            }
            else {
              plainInputs.add(name)
            }
          }

        var hasType = false
        if (plainInputs.isNotEmpty()) {
          hasType = true
          append("Pick<").append(directiveType).append(", ")
          plainInputs
            .forEachIndexed { index, fieldName ->
              if (index > 0) {
                append(" | ")
              }
              append("\"$fieldName\"")
            }
          append(">")
        }
        if (coercedInputs.isNotEmpty()) {
          if (hasType) {
            append(" & ")
          }
          hasType = true
          append("{").newLine()
          for (input in coercedInputs) {
            append(input).append(": typeof $typeName.$NG_ACCEPT_INPUT_TYPE_PREFIX$input;").newLine()
          }
          append("}")
        }
        if (signalInputs.isNotEmpty()) {
          if (hasType) {
            append(" & ")
          }
          append(referenceExternalType(R3Identifiers.UnwrapDirectiveSignalInputs))
            .append("<").append(directiveType).append(", ")
          signalInputs
            .forEachIndexed { index, fieldName ->
              if (index > 0) {
                append(" | ")
              }
              append("\"$fieldName\"")
            }
          append(">")

        }
        append(") => $typeName<")
        cls.typeParameters.forEachIndexed { index, typeScriptTypeParameter ->
          if (index > 0) {
            append(", ")
          }
          append(typeScriptTypeParameter.name ?: "?")
        }
        append("> = null!;")
      }
    }.toList()

  private fun TypeScriptType.toExpression(): Expression = Expression {
    withSourceFile(containingFile) {
      withSupportReverseTypes {
        withIgnoreMappings {
          withSourceSpan(textRange) {
            this@withSourceSpan.buildTypeExpression(this@toExpression)
          }
        }
      }
    }
  }

  private fun Expression.ExpressionBuilder.buildTypeExpression(type: TypeScriptType) {
    type.acceptChildren(object : JSRecursiveWalkingElementVisitor() {
      override fun visitElement(element: PsiElement) {
        if (element is LeafPsiElement) {
          append(element.text, element.textRange.takeIf { element !is PsiWhiteSpace })
        }
        else {
          super.visitElement(element)
        }
      }

      override fun visitJSReferenceExpression(node: JSReferenceExpression) {
        if (node.qualifier == null) {
          var importSpecifierKind = ImportExportSpecifierKind.IMPORT
          val templateTarget = node.resolve().let { resolveResult ->
            if (resolveResult is ES6ImportSpecifier) {
              importSpecifierKind = resolveResult.specifierKind
              resolveResult.resolveOverAliases().firstOrNull { it.isValidResult && it.element != null }?.element
            }
            else
              resolveResult
          }
          if (templateTarget !is JSQualifiedNamedElement) {
            append(node.text, node.textRange)
          }
          else {
            append(reference(templateTarget, importSpecifierKind), node.textRange)
          }
        }
        else {
          super.visitJSReferenceExpression(node)
        }
      }
    })
  }

  private data class ImportInfo(
    val packageName: String,
    val isDefault: Boolean,
    val kind: ImportExportSpecifierKind,
  )
}


internal class OutOfBandDiagnosticRecorder {

  private val diagnostics = mutableSetOf<Angular2TemplateTranspiler.Diagnostic>()

  fun getDiagnostics(): Set<Angular2TemplateTranspiler.Diagnostic> =
    diagnostics

  fun deferredComponentUsedEagerly(id: Any, node: TmplAstElement) {
  }

  fun suboptimalTypeInference(id: TemplateId, variables: Collection<TmplAstVariable>) {
  }

  fun duplicateTemplateVar(id: TemplateId, v: TmplAstVariable, firstDecl: TmplAstVariable) {
  }

  fun missingReferenceTarget(id: TemplateId, ref: TmplAstReference) {
  }

  fun splitTwoWayBinding(
    id: TemplateId, input: TmplAstBoundAttribute, output: TmplAstBoundEvent,
    directive: TmplDirectiveMetadata, outputConsumer: `TmplDirectiveMetadata|TmplAstElement`,
  ) {
  }

  fun missingPipe(pipeName: String?, pipeExpression: Angular2PipeExpression) {
    registerDiagnostics(
      DiagnosticKind.UnresolvedPipe,
      pipeExpression.methodExpression?.textRange ?: pipeExpression.textRange,
      Angular2Bundle.htmlMessage(
        "angular.inspection.unresolved-pipe.message",
        pipeName?.withColor(NG_PIPE, pipeExpression) ?: ""
      ),
      highlightType = ProblemHighlightType.LIKE_UNKNOWN_SYMBOL,
      quickFixProvider = {
        val referenceExpression = pipeExpression.methodExpression as? Angular2PipeReferenceExpression
                                  ?: return@registerDiagnostics LocalQuickFix.EMPTY_ARRAY
        val myFixes = SmartList<LocalQuickFix>()
        Angular2FixesFactory.addUnresolvedDeclarationFixes(referenceExpression, myFixes)
        myFixes.toTypedArray()
      },
    )
  }

  fun deferredPipeUsedEagerly(id: TemplateId, pipe: Angular2PipeExpression) {

  }

  fun illegalForLoopTrackAccess(block: TmplAstForLoopBlock, ast: JSReferenceExpression) {
    registerDiagnostics(
      DiagnosticKind.IllegalForLoopTrackAccess,
      ast.textRange,
      Angular2Bundle.htmlMessage(
        "angular.inspection.illegal-for-loop-access.message",
        ast.text.withColor(TextAttributesKind.TS_LOCAL_VARIABLE, ast),
        sequenceOfNotNull(block.item).plus(block.contextVariables.get("\$index").map { it.first })
          .joinToString(", ") { it.name.withColor(TextAttributesKind.TS_LOCAL_VARIABLE, ast) },
      ),
      highlightType = ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
    )
  }

  fun controlFlowPreventingContentProjection(
    id: TemplateId, category: ts.DiagnosticCategory,
    child: TmplAstNode, componentName: String,
    originalSelector: String?, root: TmplAstBlockNodeWithChildren,
    hostPreserveWhitespaces: Boolean,
  ) {

  }

  fun conflictingDeclaration(id: TemplateId, second: TmplAstLetDeclaration) {

  }

  fun illegalWriteToLetDeclaration(id: TemplateId, node: JSReferenceExpression, target: TmplAstLetDeclaration) {

  }

  fun letUsedBeforeDefinition(id: TemplateId, node: JSReferenceExpression, target: TmplAstLetDeclaration) {

  }

  private fun registerDiagnostics(
    kind: DiagnosticKind,
    range: TextRange,
    message: String,
    category: String? = null,
    highlightType: ProblemHighlightType? = null,
    quickFixProvider: () -> Array<LocalQuickFix>? = { null },
  ) {
    diagnostics.add(DiagnosticData(
      kind, range.startOffset, range.length, message, category, highlightType, quickFixProvider
    ))
  }

}

internal fun requiresInlineTypeCtor(node: TypeScriptClass?, env: Environment): Boolean {
  // The class requires an inline type constructor if it has generic type bounds that can not be
  // emitted into the provided type-check environment.
  return node != null && !checkIfGenericTypeBoundsCanBeEmitted(node, env);
}

internal fun checkIfGenericTypeBoundsCanBeEmitted(node: TypeScriptClass, env: Environment): Boolean {
  // Generic type parameters are considered context free if they can be emitted into any context.
  val emitter = TypeParameterEmitter(node.typeParameters);
  return emitter.canEmit { ref -> env.canReferenceType(ref) };
}

internal data class DiagnosticData(
  override val kind: DiagnosticKind,
  override val startOffset: Int,
  override val length: Int,
  override val message: String,
  override val category: String? = null,
  override val highlightType: ProblemHighlightType? = null,
  private val quickFixProvider: () -> Array<LocalQuickFix>? = { null },
) : Angular2TemplateTranspiler.Diagnostic {
  override fun offsetBy(offset: Int): Angular2TemplateTranspiler.Diagnostic =
    copy(startOffset = startOffset + offset)

  override val quickFixes: Array<LocalQuickFix>?
    get() = quickFixProvider()

  override fun equals(other: Any?): Boolean =
    other === this ||
    other is DiagnosticData
    && other.kind == kind
    && other.startOffset == startOffset
    && other.length == length
    && other.message == message
    && other.category == category
    && other.highlightType == highlightType

  override fun hashCode(): Int {
    var result = kind.hashCode()
    result = 31 * result + startOffset
    result = 31 * result + length
    result = 31 * result + message.hashCode()
    result = 31 * result + category.hashCode()
    result = 31 * result + highlightType.hashCode()
    return result
  }
}
