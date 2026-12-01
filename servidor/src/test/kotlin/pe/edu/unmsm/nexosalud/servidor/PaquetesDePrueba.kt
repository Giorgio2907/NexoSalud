package pe.edu.unmsm.nexosalud.servidor

// Un paquete FHIR mínimo pero válido, para las pruebas.
// Va sin espacios después de ":" para que los replace de las pruebas coincidan.
fun paqueteValido(codigo: String = "PAC-0001"): String = """
{"resourceType":"Bundle","type":"document",
 "identifier":{"system":"urn:nexosalud:resumen","value":"1-1"},
 "timestamp":"2026-11-27T09:00:00-05:00",
 "entry":[
  {"fullUrl":"urn:uuid:11111111-1111-1111-1111-111111111111","resource":{
    "resourceType":"Composition","status":"final",
    "type":{"coding":[{"system":"http://loinc.org","code":"60591-5"}]},
    "subject":{"reference":"urn:uuid:22222222-2222-2222-2222-222222222222"},
    "date":"2026-11-27T09:00:00-05:00",
    "author":[{"reference":"urn:uuid:33333333-3333-3333-3333-333333333333"}],
    "title":"Resumen clínico del paciente",
    "section":[{"title":"Condiciones del paciente",
      "entry":[{"reference":"urn:uuid:44444444-4444-4444-4444-444444444444"}]}]
  }},
  {"fullUrl":"urn:uuid:22222222-2222-2222-2222-222222222222","resource":{
    "resourceType":"Patient",
    "identifier":[{"system":"urn:nexosalud:codigoanonimizado","value":"$codigo"}]}},
  {"fullUrl":"urn:uuid:33333333-3333-3333-3333-333333333333","resource":{
    "resourceType":"Organization","name":"CMI El Progreso"}},
  {"fullUrl":"urn:uuid:44444444-4444-4444-4444-444444444444","resource":{
    "resourceType":"Condition",
    "code":{"coding":[{"system":"http://hl7.org/fhir/sid/icd-10","code":"I10","display":"Hipertensión esencial"}]},
    "subject":{"reference":"urn:uuid:22222222-2222-2222-2222-222222222222"}}}
 ]}
""".trimIndent()
