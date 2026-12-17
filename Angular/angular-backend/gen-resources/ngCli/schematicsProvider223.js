"use strict";
const path = require("path");
// Angular CLI 22.3 is an ESM bundle without the `src/` modules, so this provider uses only the public devkit API.
const DEFAULT_SCHEMATICS_COLLECTION = "@schematics/angular";
const cliPackageDir = path.dirname(require.resolve("@angular/cli/package.json"));
const { NodeWorkflow } = require(require.resolve("@angular-devkit/schematics/tools", { paths: [cliPackageDir] }));
function createWorkflow(collectionName) {
    const root = process.cwd();
    // The same resolve order as `SchematicsCommandModule.getResolvePaths` of Angular CLI 14-22.2
    const resolvePaths = collectionName === DEFAULT_SCHEMATICS_COLLECTION
        ? [cliPackageDir, root]
        : [root, cliPackageDir];
    return new NodeWorkflow(root, { resolvePaths });
}
const schematicsProvider = Promise.resolve({
    getCollection(collectionName) {
        return createWorkflow(collectionName).engine.createCollection(collectionName);
    },
    listSchematics(collection) {
        return collection.listSchematicNames(false);
    },
    getSchematic(collection, schematicName, allowPrivate) {
        return collection.createSchematic(schematicName, allowPrivate);
    },
    getDefaultSchematicCollection() {
        return DEFAULT_SCHEMATICS_COLLECTION;
    }
});
module.exports = schematicsProvider;
