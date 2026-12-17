/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.util.sql;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;

/**
 * {@link TransactionManager#isTransactionInProgress(fr.paris.lutece.portal.service.plugin.Plugin)}: a caller transaction is seen whether it is a Lutece
 * transaction or a transaction managed by the container (JTA, CDI {@code @Transactional}), active or marked rollback only
 */
public class TransactionManagerTransactionInProgressTest extends LuteceTestCase
{
    @AfterEach
    public void tearDown( )
    {
        TransactionManager.rollBackEveryTransaction( );
        TransactionManager.clear( );
        DAOUtil.resetTransactionSynchronizationManagers( );
    }

    /**
     * No transaction: none in progress
     */
    @Test
    public void testNoTransaction( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ManagedTransaction( false, false ) ) );

        assertFalse( TransactionManager.isTransactionInProgress( null ) );
    }

    /**
     * A Lutece transaction on the default pool is in progress until it is committed
     */
    @Test
    public void testLuteceTransaction( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( ) );

        TransactionManager.beginTransaction( null );
        assertTrue( TransactionManager.isTransactionInProgress( null ) );
        TransactionManager.commitTransaction( null );
        assertFalse( TransactionManager.isTransactionInProgress( null ) );
    }

    /**
     * An active managed transaction (JTA, as a CDI {@code @Transactional} method starts one), whatever the pool provider
     */
    @Test
    public void testActiveManagedTransaction( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ManagedTransaction( true, true ) ) );

        assertTrue( TransactionManager.isTransactionInProgress( null ) );
    }

    /**
     * A managed transaction marked rollback only is not active, but it is still in progress: the code must not commit on its own
     */
    @Test
    public void testManagedTransactionMarkedRollbackOnly( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ManagedTransaction( false, true ) ) );

        assertTrue( TransactionManager.isTransactionInProgress( null ) );
    }

    /**
     * A managed transaction, with its status
     */
    private static class ManagedTransaction implements ITransactionSynchronizationManager
    {
        private final boolean _bActive;
        private final boolean _bInProgress;

        ManagedTransaction( boolean bActive, boolean bInProgress )
        {
            _bActive = bActive;
            _bInProgress = bInProgress;
        }

        @Override
        public boolean isSynchronizationActive( )
        {
            return _bActive;
        }

        @Override
        public boolean isTransactionInProgress( )
        {
            return _bInProgress;
        }

        @Override
        public TransactionSynchronizationContext registerSynchronization( TransactionSynchronizationContext context ) throws SQLException
        {
            return context;
        }
    }
}
