CREATE UNIQUE INDEX uq_repair_orders_mechanic_in_progress
    ON repair_orders (mechanic_id)
    WHERE status = 'IN_PROGRESS';
