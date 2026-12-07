# API response choices

`POST /api/orders/{orderId}/jobs/{jobId}/complete` returns the completed job as a `JobResponse`.

The single-job creation route responds from the `RepairJob` returned by `RepairOrderService.addJob`. The batch route responds with the list returned by `RepairOrderService.addJobs`. Both service methods persist the order with `saveAndFlush` before returning, so generated job IDs are assigned. The completion route responds from the `RepairJob` returned by `RepairOrderService.completeJob`; the controller makes one service call for that action.
