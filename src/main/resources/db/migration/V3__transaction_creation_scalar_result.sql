CREATE OR REPLACE FUNCTION public.create_finance_transaction_id(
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
RETURNS UUID
LANGUAGE sql
SET search_path = public
AS $$
    SELECT transaction_id
    FROM create_finance_transaction(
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
