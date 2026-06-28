CREATE TABLE wallets (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('CASH', 'CARD', 'SAVINGS', 'DEBT', 'OTHER')),
    initial_balance NUMERIC(19, 2) NOT NULL DEFAULT 0,
    current_balance NUMERIC(19, 2) NOT NULL DEFAULT 0,
    currency CHAR(3) NOT NULL DEFAULT 'RUB' CHECK (currency = 'RUB'),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    color VARCHAR(7) NOT NULL CHECK (color ~ '^#[0-9A-Fa-f]{6}$'),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_category_name_type UNIQUE (name, type)
);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    type VARCHAR(20) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE', 'TRANSFER')),
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    category_id UUID REFERENCES categories(id),
    source_wallet_id UUID REFERENCES wallets(id),
    target_wallet_id UUID REFERENCES wallets(id),
    payment_method VARCHAR(20) CHECK (payment_method IN ('CASH', 'CARD', 'OTHER')),
    comment VARCHAR(500),
    operation_date TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_transaction_shape CHECK (
        (type = 'INCOME' AND category_id IS NOT NULL AND source_wallet_id IS NULL
            AND target_wallet_id IS NOT NULL AND payment_method IS NOT NULL)
        OR
        (type = 'EXPENSE' AND category_id IS NOT NULL AND source_wallet_id IS NOT NULL
            AND target_wallet_id IS NULL AND payment_method IS NOT NULL)
        OR
        (type = 'TRANSFER' AND category_id IS NULL AND source_wallet_id IS NOT NULL
            AND target_wallet_id IS NOT NULL AND source_wallet_id <> target_wallet_id
            AND payment_method IS NULL)
    )
);

CREATE TABLE app_settings (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    currency CHAR(3) NOT NULL DEFAULT 'RUB' CHECK (currency = 'RUB'),
    theme VARCHAR(20) NOT NULL DEFAULT 'SYSTEM' CHECK (theme IN ('SYSTEM', 'LIGHT', 'DARK')),
    time_zone VARCHAR(100) NOT NULL DEFAULT 'Europe/Moscow',
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transactions_operation_date ON transactions(operation_date DESC);
CREATE INDEX idx_transactions_type_date ON transactions(type, operation_date DESC);
CREATE INDEX idx_transactions_category_date ON transactions(category_id, operation_date DESC);
CREATE INDEX idx_transactions_source_wallet ON transactions(source_wallet_id, operation_date DESC);
CREATE INDEX idx_transactions_target_wallet ON transactions(target_wallet_id, operation_date DESC);

INSERT INTO app_settings(id, currency, theme, time_zone, updated_at)
VALUES (1, 'RUB', 'SYSTEM', 'Europe/Moscow', CURRENT_TIMESTAMP);

INSERT INTO categories(id, name, type, color, archived, created_at, updated_at) VALUES
    ('10000000-0000-0000-0000-000000000001', 'Еда', 'EXPENSE', '#F97316', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000002', 'Транспорт', 'EXPENSE', '#3B82F6', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000003', 'Жильё', 'EXPENSE', '#8B5CF6', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000004', 'Связь', 'EXPENSE', '#06B6D4', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000005', 'Развлечения', 'EXPENSE', '#EC4899', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000006', 'Здоровье', 'EXPENSE', '#EF4444', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000007', 'Покупки', 'EXPENSE', '#14B8A6', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000008', 'Другое', 'EXPENSE', '#6B7280', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000001', 'Зарплата', 'INCOME', '#22C55E', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000002', 'Фриланс', 'INCOME', '#10B981', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000003', 'Подарок', 'INCOME', '#A855F7', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000004', 'Возврат долга', 'INCOME', '#84CC16', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000005', 'Другое', 'INCOME', '#6B7280', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
