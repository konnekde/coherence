def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.datedHistory(basedir, basedir, ['2026-03-02T10:00:00Z', '2026-03-04T10:00:00Z', '2026-03-17T10:00:00Z',
                                        '2026-03-18T10:00:00Z'])
return true
