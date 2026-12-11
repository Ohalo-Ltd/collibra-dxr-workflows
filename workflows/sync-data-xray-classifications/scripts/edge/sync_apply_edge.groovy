// sync_apply_edge.groovy  (interactive; Collibra Cloud + Edge variant)
//
// ASYNC task after the catalogue loop: assemble the catalogue from the fetched
// lists and details and sync it into Collibra (shared/classification_sync.groovy),
// stamping each asset's numeric DataXray Index ID. Never throws — a failure is
// recorded in syncFailed/dxrErrorMessage and the "Sync Failed" form shows it.

// {{include:dxr_model.groovy}}
// {{include:dxr_edge_sync.groovy}}
// {{include:classification_sync.groovy}}

def ids = dxrModelIds()
if (execution.getVariable('syncFailed') == true) { return }

def classifications = buildEdgeSyncCatalogue(readJsonVariable('classIndex', [:]))
loggerApi.info("DataXray catalogue assembled: ${classifications.size()} classification(s); syncing into Collibra")

boolean annotatorsComplete = edgeSyncAnnotatorsComplete()
// When the extractor list was skipped as oversized, spare extractors from
// retirement — a tagged extractor is absent this run only because its list was
// skipped, not because DataXray deleted it.
boolean extractorsSkipped = readJsonVariable('dxrSyncSkippedLists', []).contains('extractors')
def noRetire = annotatorsComplete ? [] : [ids.annotatorTypeId]
if (extractorsSkipped) { noRetire = noRetire + [ids.extractorTypeId] }
def res = syncClassificationCatalog(classifications, (execution.getVariable('dataxrayUrl') ?: '').toString(),
                                    [indexIdAttrTypeId: ids.dataxrayIndexIdAttrTypeId,
                                     noRetireTypeIds: noRetire])
if (!annotatorsComplete) {
    res.failures << "Note: DataXray's full annotator list exceeds Collibra's External API response limit, so only annotators with findings were synced and no annotator was retired this run"
}
if (extractorsSkipped) {
    res.failures << "Note: Collibra did not return DataXray's extractor list (refused as oversized, or an empty server error), so extractors were not synced or retired this run"
}

execution.setVariable('syncCreatedCount', res.created)
execution.setVariable('syncUpdatedCount', res.updated)
execution.setVariable('syncRetiredCount', res.retired)
execution.setVariable('syncSkippedCount', res.skipped)
execution.setVariable('syncFailedCount',  res.failed)
execution.setVariable('syncFailures',     res.failures.join('; '))
execution.setVariable('syncFailuresDisplay', res.failures.isEmpty() ? 'None' : res.failures.join('; '))

if (res.created == 0 && res.updated == 0 && res.failed > 0) {
    def msg = "All ${res.failed} classification(s) failed to sync. First error: ${res.failures[0]}".toString()
    loggerApi.error("DataXray sync failed: ${msg}")
    execution.setVariable('syncFailed', true)
    execution.setVariable('dxrErrorMessage', msg)
}
