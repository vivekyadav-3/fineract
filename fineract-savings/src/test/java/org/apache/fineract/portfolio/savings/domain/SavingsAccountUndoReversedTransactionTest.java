/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.fineract.portfolio.savings.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.fineract.infrastructure.core.domain.FineractPlatformTenant;
import org.apache.fineract.infrastructure.core.service.ThreadLocalContextUtil;
import org.apache.fineract.portfolio.savings.exception.SavingsAccountTransactionNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SavingsAccountUndoReversedTransactionTest {

    @BeforeEach
    void setUp() {
        ThreadLocalContextUtil.setTenant(new FineractPlatformTenant(1L, "default", "Default", "UTC", null));
    }

    @AfterEach
    void tearDown() {
        ThreadLocalContextUtil.reset();
    }

    @Test
    void undoTransactionByIdRejectsRepeatedUndoAfterReversal() {
        final SavingsAccount account = new SavingsAccount();
        final SavingsAccountTransaction transaction = mockTransaction(101L, false);
        account.transactions.add(transaction);

        account.undoTransaction(101L);
        assertThat(transaction.isReversed()).isTrue();

        assertThatThrownBy(() -> account.undoTransaction(101L)).isInstanceOf(SavingsAccountTransactionNotFoundException.class);
    }

    @Test
    void undoTransactionByIdRejectsReversedTransactionWhenAnotherActiveTransactionExists() {
        final SavingsAccount account = new SavingsAccount();
        final SavingsAccountTransaction reversedOriginal = mockTransaction(101L, true);
        final SavingsAccountTransaction activeReplacement = mockTransaction(102L, false);
        account.transactions.add(reversedOriginal);
        account.transactions.add(activeReplacement);

        assertThatThrownBy(() -> account.undoTransaction(101L)).isInstanceOf(SavingsAccountTransactionNotFoundException.class);

        verify(reversedOriginal, never()).reverse();
        verify(activeReplacement, never()).reverse();
        assertThat(activeReplacement.isReversed()).isFalse();
    }

    @Test
    void undoSavingsTransactionByIdRejectsAlreadyReversedTransaction() {
        final SavingsAccount account = new SavingsAccount();
        final SavingsAccountTransaction reversedTransaction = mockTransaction(201L, true);
        account.savingsAccountTransactions.add(reversedTransaction);

        assertThatThrownBy(() -> account.undoSavingsTransaction(201L)).isInstanceOf(SavingsAccountTransactionNotFoundException.class);
        verify(reversedTransaction, never()).reverse();
    }

    @Test
    void undoTransactionEntityRejectsAlreadyReversedTransaction() {
        final SavingsAccount account = new SavingsAccount();
        final SavingsAccountTransaction reversedTransaction = mockTransaction(301L, true);

        assertThatThrownBy(() -> account.undoTransaction(reversedTransaction))
                .isInstanceOf(SavingsAccountTransactionNotFoundException.class);
        verify(reversedTransaction, never()).reverse();
    }

    private static SavingsAccountTransaction mockTransaction(final Long id, final boolean initiallyReversed) {
        final SavingsAccountTransaction transaction = mock(SavingsAccountTransaction.class);
        final AtomicBoolean reversed = new AtomicBoolean(initiallyReversed);
        when(transaction.getId()).thenReturn(id);
        when(transaction.isIdentifiedBy(id)).thenReturn(true);
        when(transaction.getTransactionDate()).thenReturn(LocalDate.of(2026, 11, 20));
        when(transaction.isReversed()).thenAnswer(invocation -> reversed.get());
        when(transaction.isNotReversed()).thenAnswer(invocation -> !reversed.get());
        doAnswer(invocation -> {
            reversed.set(true);
            return null;
        }).when(transaction).reverse();
        return transaction;
    }
}
