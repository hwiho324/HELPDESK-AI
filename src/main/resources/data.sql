INSERT INTO orders (id, owner_id, item, status, eta)
VALUES
    ('12345', 'user1', '무선 이어폰', 'SHIPPING', CURRENT_DATE + 2),
    ('23456', 'user1', '기계식 키보드', 'PREPARING', CURRENT_DATE + 4),
    ('99999', 'user2', '게이밍 모니터', 'SHIPPING', CURRENT_DATE + 1)
ON CONFLICT (id) DO NOTHING;

