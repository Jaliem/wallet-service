package com.jaliem.wallet;

class InsufficientFundsException extends RuntimeException {
    InsufficientFundsException(Long walletId) { super("Wallet " + walletId + " has insufficient funds"); }
}

class WalletNotFoundException extends RuntimeException {
    WalletNotFoundException() { super("Wallet not found"); }
}

class InvalidTransferException extends RuntimeException {
    InvalidTransferException(String message) { super(message); }
}

class IdempotencyConflictException extends RuntimeException {
    IdempotencyConflictException() { super("Idempotency-Key was already used with a different request"); }
}
