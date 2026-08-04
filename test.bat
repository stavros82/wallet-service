@echo off
setlocal enabledelayedexpansion

set HOST=localhost:9090
set PROTO=src\main\proto\wallet.proto
set PASS=0
set FAIL=0

echo ============================================================
echo  Wallet Service gRPC Test Suite
echo ============================================================
echo.

:: ---------------------------------------------------------------
:test
:: Usage: call :run "test name" "method" "payload" "expect_error"
:: expect_error=1 means we expect a gRPC error status
:: ---------------------------------------------------------------

echo [1] GetBalance - player 1 (seed data)
grpcurl -plaintext -proto %PROTO% -d "{\"player_id\": 1}" %HOST% wallet.WalletService/GetBalance
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [2] GetBalance - player not found (expect NOT_FOUND)
grpcurl -plaintext -proto %PROTO% -d "{\"player_id\": 99999}" %HOST% wallet.WalletService/GetBalance
if not %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [3] Credit - player 1 deposit
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-credit-001\", \"player_id\": 1, \"currency\": \"USD\", \"amount\": 50000, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Credit
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [4] Credit - duplicate transaction_id (expect duplicate=true)
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-credit-001\", \"player_id\": 1, \"currency\": \"USD\", \"amount\": 50000, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Credit
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [5] Debit - player 1 bet
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-debit-001\", \"player_id\": 1, \"currency\": \"USD\", \"amount\": 10000, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Debit
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [6] Debit - duplicate transaction_id (expect duplicate=true)
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-debit-001\", \"player_id\": 1, \"currency\": \"USD\", \"amount\": 10000, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Debit
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [7] Debit - insufficient funds (expect FAILED_PRECONDITION)
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-debit-overdraft\", \"player_id\": 1, \"currency\": \"USD\", \"amount\": 999999999, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Debit
if not %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [8] Debit - currency mismatch (expect INVALID_ARGUMENT)
grpcurl -plaintext -proto %PROTO% -d "{\"transaction_id\": \"test-debit-currency\", \"player_id\": 1, \"currency\": \"EUR\", \"amount\": 1000, \"provider_id\": \"test\"}" %HOST% wallet.WalletService/Debit
if not %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [9] GetBalance - player 2 (EUR wallet)
grpcurl -plaintext -proto %PROTO% -d "{\"player_id\": 2}" %HOST% wallet.WalletService/GetBalance
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo [10] GetBalance - player 3 (zero balance)
grpcurl -plaintext -proto %PROTO% -d "{\"player_id\": 3}" %HOST% wallet.WalletService/GetBalance
if %errorlevel%==0 (echo PASS & set /a PASS+=1) else (echo FAIL & set /a FAIL+=1)
echo.

echo ============================================================
echo  Results: %PASS% passed, %FAIL% failed
echo ============================================================
endlocal
