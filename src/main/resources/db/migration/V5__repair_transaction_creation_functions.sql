CREATE OR REPLACE FUNCTION public.create_finance_transaction(
    p_id UUID,
    p_type VARCHAR,
    p_amount NUMERIC,
    p_category_id UUID,
    p_source_wallet_id UUID,
    p_target_wallet_id UUID,
    p_payment_method VARCHAR,
    p_comment VARCHAR,
    p_operation_date TIMESTAMPTZ,
    p_created_at TIMESTAMPTZ,
    p_updated_at TIMESTAMPTZ
)
RETURNS TABLE (
    transaction_id UUID,
    transaction_type VARCHAR,
    transaction_amount NUMERIC,
    transaction_category_id UUID,
    transaction_source_wallet_id UUID,
    transaction_target_wallet_id UUID,
    transaction_payment_method VARCHAR,
    transaction_comment VARCHAR,
    transaction_operation_date TIMESTAMPTZ,
    transaction_created_at TIMESTAMPTZ,
    transaction_updated_at TIMESTAMPTZ,
    category_name VARCHAR,
    category_type VARCHAR,
    category_color VARCHAR,
    source_wallet_name VARCHAR,
    source_wallet_type VARCHAR,
    source_wallet_currency CHAR(3),
    target_wallet_name VARCHAR,
    target_wallet_type VARCHAR,
    target_wallet_currency CHAR(3)
)
LANGUAGE plpgsql
SET search_path = public
AS $$
DECLARE
    v_category categories%ROWTYPE;
    v_source wallets%ROWTYPE;
    v_target wallets%ROWTYPE;
BEGIN
    IF p_amount IS NULL OR p_amount <= 0 THEN
        RAISE EXCEPTION 'amount must be positive' USING ERRCODE = '23514';
    END IF;

    IF p_type = 'INCOME' THEN
        IF p_category_id IS NULL OR p_source_wallet_id IS NOT NULL
            OR p_target_wallet_id IS NULL OR p_payment_method IS NULL THEN
            RAISE EXCEPTION 'invalid income shape' USING ERRCODE = '23514';
        END IF;
    ELSIF p_type = 'EXPENSE' THEN
        IF p_category_id IS NULL OR p_source_wallet_id IS NULL
            OR p_target_wallet_id IS NOT NULL OR p_payment_method IS NULL THEN
            RAISE EXCEPTION 'invalid expense shape' USING ERRCODE = '23514';
        END IF;
    ELSIF p_type = 'TRANSFER' THEN
        IF p_category_id IS NOT NULL OR p_source_wallet_id IS NULL
            OR p_target_wallet_id IS NULL OR p_source_wallet_id = p_target_wallet_id
            OR p_payment_method IS NOT NULL THEN
            RAISE EXCEPTION 'invalid transfer shape' USING ERRCODE = '23514';
        END IF;
    ELSE
        RAISE EXCEPTION 'unknown transaction type' USING ERRCODE = '23514';
    END IF;

    IF p_category_id IS NOT NULL THEN
        SELECT * INTO v_category FROM categories WHERE id = p_category_id;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'category not found' USING ERRCODE = '23503';
        END IF;
        IF v_category.archived OR v_category.type <> p_type THEN
            RAISE EXCEPTION 'category is unavailable for this transaction' USING ERRCODE = '23514';
        END IF;
    END IF;

    PERFORM w.id
    FROM wallets w
    WHERE w.id IN (p_source_wallet_id, p_target_wallet_id)
    ORDER BY w.id
    FOR UPDATE;

    IF p_source_wallet_id IS NOT NULL THEN
        SELECT * INTO v_source FROM wallets WHERE id = p_source_wallet_id;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'source wallet not found' USING ERRCODE = '23503';
        END IF;
        IF v_source.archived THEN
            RAISE EXCEPTION 'source wallet is archived' USING ERRCODE = '23514';
        END IF;
    END IF;

    IF p_target_wallet_id IS NOT NULL THEN
        SELECT * INTO v_target FROM wallets WHERE id = p_target_wallet_id;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'target wallet not found' USING ERRCODE = '23503';
        END IF;
        IF v_target.archived THEN
            RAISE EXCEPTION 'target wallet is archived' USING ERRCODE = '23514';
        END IF;
    END IF;

    IF p_type = 'INCOME' THEN
        UPDATE wallets
        SET current_balance = current_balance + p_amount, updated_at = p_updated_at
        WHERE id = p_target_wallet_id;
    ELSIF p_type = 'EXPENSE' THEN
        UPDATE wallets
        SET current_balance = current_balance - p_amount, updated_at = p_updated_at
        WHERE id = p_source_wallet_id;
    ELSE
        UPDATE wallets
        SET current_balance = current_balance - p_amount, updated_at = p_updated_at
        WHERE id = p_source_wallet_id;
        UPDATE wallets
        SET current_balance = current_balance + p_amount, updated_at = p_updated_at
        WHERE id = p_target_wallet_id;
    END IF;

    INSERT INTO transactions(
        id, type, amount, category_id, source_wallet_id, target_wallet_id,
        payment_method, comment, operation_date, created_at, updated_at
    ) VALUES (
        p_id, p_type, p_amount, p_category_id, p_source_wallet_id, p_target_wallet_id,
        p_payment_method, p_comment, p_operation_date, p_created_at, p_updated_at
    );

    RETURN QUERY
    SELECT
        t.id, t.type, t.amount, t.category_id, t.source_wallet_id, t.target_wallet_id,
        t.payment_method, t.comment, t.operation_date, t.created_at, t.updated_at,
        c.name, c.type, c.color,
        sw.name, sw.type, sw.currency,
        tw.name, tw.type, tw.currency
    FROM transactions t
    LEFT JOIN categories c ON c.id = t.category_id
    LEFT JOIN wallets sw ON sw.id = t.source_wallet_id
    LEFT JOIN wallets tw ON tw.id = t.target_wallet_id
    WHERE t.id = p_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_finance_transaction_json(
    p_id UUID,
    p_type VARCHAR,
    p_amount NUMERIC,
    p_category_id UUID,
    p_source_wallet_id UUID,
    p_target_wallet_id UUID,
    p_payment_method VARCHAR,
    p_comment VARCHAR,
    p_operation_date TIMESTAMPTZ,
    p_created_at TIMESTAMPTZ,
    p_updated_at TIMESTAMPTZ
)
RETURNS JSONB
LANGUAGE sql
SET search_path = public
AS $$
    SELECT jsonb_build_object(
        'transactionId', transaction_id,
        'transactionType', transaction_type,
        'transactionAmount', transaction_amount,
        'transactionCategoryId', transaction_category_id,
        'transactionSourceWalletId', transaction_source_wallet_id,
        'transactionTargetWalletId', transaction_target_wallet_id,
        'transactionPaymentMethod', transaction_payment_method,
        'transactionComment', transaction_comment,
        'transactionOperationDate', transaction_operation_date,
        'transactionCreatedAt', transaction_created_at,
        'transactionUpdatedAt', transaction_updated_at,
        'categoryName', category_name,
        'categoryType', category_type,
        'categoryColor', category_color,
        'sourceWalletName', source_wallet_name,
        'sourceWalletType', source_wallet_type,
        'sourceWalletCurrency', source_wallet_currency,
        'targetWalletName', target_wallet_name,
        'targetWalletType', target_wallet_type,
        'targetWalletCurrency', target_wallet_currency
    )
    FROM public.create_finance_transaction(
        p_id,
        p_type,
        p_amount,
        p_category_id,
        p_source_wallet_id,
        p_target_wallet_id,
        p_payment_method,
        p_comment,
        p_operation_date,
        p_created_at,
        p_updated_at
    );
$$;
