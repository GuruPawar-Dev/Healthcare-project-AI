# Knowledge Base Folder

Place your healthcare policy documents here for ingestion into the vector store.

## Supported File Types
- PDF (.pdf)
- Microsoft Word (.docx)
- Text files (.txt)

## Document Types
When ingesting documents, you can specify the following metadata:

- **documentType**: SOP, INSURANCE, TRIAGE, FACILITY, APPOINTMENT, PATIENT_RIGHTS
- **department**: e.g., cardiology, orthopedics, emergency, radiology
- **facility**: e.g., main-hospital, north-wing, outpatient-center
- **symptomCategory**: e.g., respiratory, cardiac, neurological, gastrointestinal
- **insurancePlan**: e.g., premium, basic, standard

## Recommended Documents to Add

1. **Hospital SOPs (Standard Operating Procedures)**
   - Emergency department procedures
   - Admission and discharge processes
   - Patient transfer protocols

2. **Triage Guidelines**
   - Symptom severity classification
   - Emergency escalation criteria
   - First aid guidelines

3. **Insurance Information**
   - Coverage details by plan type
   - Pre-authorization requirements
   - Claim procedures

4. **Facility Information**
   - Department locations and hours
   - Visiting hours and policies
   - Parking and accessibility information

5. **Patient Rights and Safety**
   - Patient rights documentation
   - Privacy policies
   - Safety guidelines

## Ingestion Methods

### Via API
1. **Upload individual file**: `POST /ai/knowledge-base/upload`
2. **Ingest from this folder**: `POST /ai/knowledge-base/ingest/{fileName}`
3. **Ingest all files**: `POST /ai/knowledge-base/ingest-all`

### Example cURL Commands

```bash
# Upload a file with metadata
curl -X POST "http://localhost:8080/ai/knowledge-base/upload" \
  -F "file=@hospital-sop.pdf" \
  -F "documentType=SOP" \
  -F "department=emergency"

# Ingest from knowledge-base folder
curl -X POST "http://localhost:8080/ai/knowledge-base/ingest/hospital-sop.pdf" \
  -H "Content-Type: application/json" \
  -d '{"documentType": "SOP", "department": "emergency"}'

# Ingest all documents
curl -X POST "http://localhost:8080/ai/knowledge-base/ingest-all"
```
