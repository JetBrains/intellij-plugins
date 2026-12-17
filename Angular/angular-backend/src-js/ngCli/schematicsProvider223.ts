// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import {Collection, Schematic} from '@angular-devkit/schematics';
import {SchematicsProvider} from "./schematicsProvider";
import * as path from "path";

// Angular CLI 22.3 is an ESM bundle without the `src/` modules, so this provider uses only the public devkit API.
const DEFAULT_SCHEMATICS_COLLECTION = "@schematics/angular";

const cliPackageDir = path.dirname(require.resolve("@angular/cli/package.json"));
const {NodeWorkflow} = require(require.resolve("@angular-devkit/schematics/tools", {paths: [cliPackageDir]}));

function createWorkflow(collectionName: string) {
  const root = process.cwd();
  // The same resolve order as `SchematicsCommandModule.getResolvePaths` of Angular CLI 14-22.2
  const resolvePaths = collectionName === DEFAULT_SCHEMATICS_COLLECTION
                       ? [cliPackageDir, root]
                       : [root, cliPackageDir];
  return new NodeWorkflow(root, {resolvePaths});
}

const schematicsProvider: Promise<SchematicsProvider> = Promise.resolve({
  getCollection(collectionName: string): Collection<any, any> {
    return createWorkflow(collectionName).engine.createCollection(collectionName);
  },
  listSchematics(collection: any): string[] {
    return collection.listSchematicNames(false);
  },
  getSchematic(collection: Collection<any, any>, schematicName: string, allowPrivate?: boolean): Schematic<any, any> {
    return collection.createSchematic(schematicName, allowPrivate);
  },
  getDefaultSchematicCollection(): string {
    return DEFAULT_SCHEMATICS_COLLECTION;
  }
})

export = schematicsProvider;
