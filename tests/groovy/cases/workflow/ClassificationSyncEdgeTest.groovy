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

test('an oversized extractor list is skipped, not retried, and no extractor is retired', variant: 'edge') {
    // An extractor already in Collibra, tagged by a previous sync, would be
    // retired if the skipped (empty) list were trusted — the anti-goal guard.
    def existing = classification('IBAN', 'extractor', indexId: '5', tags: ['dataxray-classification-sync'])
    dxr.tags << [id: '7', uuid: UUID.randomUUID().toString(), name: 'Contacts', description: '', type: 'STANDARD']
    dxr.dataClasses.regexes = [[id: '12', uuid: UUID.randomUUID().toString(), name: 'Email', type: 'Regular Expression', description: '']]
    dxr.refuseCatalogueLists = ['extractors'] as Set

    def r = run('sync-data-xray-classifications-nightly')

    assert r.state == 'completed' : r.toString()
    assert r.var('syncFailed') != true
    assert status(existing) != 'Obsolete'
    assert fx.assets.values().any { it.typeId == ids.labelTypeId && it.name == 'Contacts' }
    assert fx.assets.values().any { it.typeId == ids.annotatorTypeId && it.name == 'Email' }
    assert r.var('syncFailures').toString().toLowerCase().contains('extractor')
    assert dxr.requests.count { it.path == '/api/metadata-extractors' } == 1
}

test('the extractor skip also fires when the refusal is an empty HTTP 500', variant: 'edge') {
    dxr.refusalAsEmpty500 = true
    dxr.tags << [id: '7', uuid: UUID.randomUUID().toString(), name: 'Contacts', description: '', type: 'STANDARD']
    dxr.refuseCatalogueLists = ['extractors'] as Set

    def r = run('sync-data-xray-classifications-nightly')

    // Not vacuous: the empty-500 must be recognised as a refusal (else the run
    // retries and aborts → syncFailed), the skip note must fire (else it was a
    // silent success), and the list must be asked for exactly once (not retried).
    assert r.state == 'completed' && r.var('syncFailed') != true : r.toString()
    assert r.var('syncFailures').toString().toLowerCase().contains('extractor')
    assert dxr.requests.count { it.path == '/api/metadata-extractors' } == 1
}

test('on-demand: a skipped extractor list reaches the results task, not Sync Failed', variant: 'edge') {
    dxr.tags << [id: '7', uuid: UUID.randomUUID().toString(), name: 'Contacts', description: '', type: 'STANDARD']
    dxr.refuseCatalogueLists = ['extractors'] as Set

    def r = run('sync-data-xray-classifications')

    assert r.state == 'waiting' && r.task.formKey == 'syncResultsForm' : r.toString()
    assert r.var('syncFailed') != true
    assert r.var('syncFailuresDisplay').toString().toLowerCase().contains('extractor')
}

test('a later run whose extractor list fits syncs and retires extractors normally', variant: 'edge') {
    // Tagged by a previous sync, not in DataXray now: a healthy run must retire it.
    def stale = classification('Old extractor', 'extractor', indexId: '9', tags: ['dataxray-classification-sync'])
    dxr.tags << [id: '7', uuid: UUID.randomUUID().toString(), name: 'Contacts', description: '', type: 'STANDARD']
    dxr.extractors << [id: '5', uuid: UUID.randomUUID().toString(), name: 'IBAN', description: '']
    dxr.dataClasses.regexes = [[id: '12', uuid: UUID.randomUUID().toString(), name: 'Email', type: 'Regular Expression', description: '']]
    // refuseCatalogueLists left empty: healthy run

    run('sync-data-xray-classifications-nightly')

    assert status(stale) == 'Obsolete'
}
