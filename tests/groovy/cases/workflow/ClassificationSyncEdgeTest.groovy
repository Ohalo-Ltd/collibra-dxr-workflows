// Sync DataXray Classifications (Collibra Cloud + Edge), run whole: the
// catalogue loop fetches /api/tags, /api/metadata-extractors and
// /api/data-classes through External API tasks and syncClassificationCatalog
// mirrors them into Collibra. Also the hotfix (#11405): an oversized extractor
// list is skipped, not retried, and no extractor is retired for it.

test('the Edge classification sync mirrors labels, annotators and extractors (happy path)', variant: 'edge') {
    dxr.tags << [id: '7', uuid: UUID.randomUUID().toString(), name: 'Contacts', description: '', type: 'STANDARD']
    dxr.extractors << [id: '5', uuid: UUID.randomUUID().toString(), name: 'IBAN', description: '']
    dxr.dataClasses.regexes = [[id: '12', uuid: UUID.randomUUID().toString(), name: 'Email', type: 'Regular Expression', description: '']]

    def r = run('sync-data-xray-classifications-nightly')

    assert r.state == 'completed' : r.toString()
    assert fx.assets.values().any { it.typeId == ids.labelTypeId && it.name == 'Contacts' }
    assert fx.assets.values().any { it.typeId == ids.extractorTypeId && it.name == 'IBAN' }
    assert fx.assets.values().any { it.typeId == ids.annotatorTypeId && it.name == 'Email' }
    assert r.var('syncFailed') != true
}
