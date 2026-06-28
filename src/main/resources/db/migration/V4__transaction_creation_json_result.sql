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
