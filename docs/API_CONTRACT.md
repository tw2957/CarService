# API response choices

`POST /api/orders/{orderId}/jobs/{jobId}/complete` returns the completed job as a `JobResponse`.

The single-job creation route responds from the same `RepairJob` instance passed to the service, whose generated ID is assigned during persistence. The batch route snapshots existing job IDs before calling `addJobs`, then returns only jobs whose IDs were not in that snapshot. This avoids identifying newly created jobs by description or list position.
