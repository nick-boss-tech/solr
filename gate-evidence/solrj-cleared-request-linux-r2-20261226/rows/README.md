# Observation rows

No `PRIOR` or `DELIVERY` rows were emitted. The controls test failed during class initialization before `testClearControls` could complete; the runner then stopped as required. Both delivery legs were unrun. See `diagnosis.json`, the controls XML, and leg-02 console log.
