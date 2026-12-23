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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * In a transaction managed by the container (JTA, connection of the server datasource), the server forbids savepoints (Open Liberty:
 * DSRA9350E): an insert that tolerates a duplicate key must not set one (LUT-36354, regression of LUT-36297). No savepoint is set in a Lutece
 * transaction either, so that the behaviour is the same
 */
public class DAOUtilContainerManagedTransactionTest extends LuteceTestCase
{
    private static final String KEY = "core.test.jta.savepoint";
    private static final String SQL_INSERT = "INSERT INTO core_datastore ( entity_key, entity_value ) VALUES ( ?, ? ) ";
    private static final String SQL_DELETE = "DELETE FROM core_datastore WHERE entity_key = ? ";

    private Connection _connection;
    private int _nSavepoints;

    @AfterEach
    public void tearDown( ) throws SQLException
    {
        DAOUtil.resetTransactionSynchronizationManagers( );
        if ( _connection != null )
        {
            _connection.rollback( );
            _connection.setAutoCommit( true );
            AppConnectionService.getDefaultConnectionService( ).freeConnection( _connection );
        }
    }

    @Test
    public void testNoSavepointInAContainerManagedTransaction( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ContainerTransactionSynchronizationManager( ) ) );

        assertTrue( insert( "first" ), "the first insert is executed" );
        assertFalse( insert( "second" ), "the duplicate key is returned as false, not thrown" );
        assertEquals( 0, _nSavepoints, "no savepoint asked in a container managed transaction" );
    }

    private boolean insert( String strValue )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT ) )
        {
            daoUtil.setString( 1, KEY );
            daoUtil.setString( 2, strValue );
            return daoUtil.executeUpdateUnlessConstraintViolation( );
        }
    }

    /**
     * Connection of the container in a global transaction: setSavepoint is refused, as the server does
     */
    private Connection containerConnection( ) throws SQLException
    {
        if ( _connection == null )
        {
            _connection = AppConnectionService.getDefaultConnectionService( ).getConnection( );
            _connection.setAutoCommit( false );
            try ( PreparedStatement statement = _connection.prepareStatement( SQL_DELETE ) )
            {
                statement.setString( 1, KEY );
                statement.executeUpdate( );
            }
        }
        Connection connection = _connection;
        Connection [ ] proxyHolder = new Connection [ 1 ];
        proxyHolder [0] = (Connection) Proxy.newProxyInstance( Connection.class.getClassLoader( ), new Class<?> [ ] {
                Connection.class
        }, ( proxy, method, args ) -> {
            if ( method.getName( ).startsWith( "setSavepoint" ) )
            {
                _nSavepoints++;
                throw new SQLException( "DSRA9350E: Operation setSavepoint is not allowed during a global transaction." );
            }
            Object result = invoke( connection, method, args );
            if ( result instanceof PreparedStatement statement )
            {
                // the statement gives back the connection of the container, as the server does
                return statementOf( statement, proxyHolder [0] );
            }
            return result;
        } );
        return proxyHolder [0];
    }

    private static PreparedStatement statementOf( PreparedStatement statement, Connection connection )
    {
        return (PreparedStatement) Proxy.newProxyInstance( PreparedStatement.class.getClassLoader( ), new Class<?> [ ] {
                PreparedStatement.class
        }, ( proxy, method, args ) -> "getConnection".equals( method.getName( ) ) ? connection : invoke( statement, method, args ) );
    }

    private static Object invoke( Object target, Method method, Object [ ] args ) throws Throwable
    {
        try
        {
            return method.invoke( target, args );
        }
        catch( InvocationTargetException e )
        {
            throw e.getCause( );
        }
    }

    /**
     * A managed transaction whose connection comes from the container, as with the datasource of the server
     */
    private class ContainerTransactionSynchronizationManager implements ITransactionSynchronizationManager
    {
        @Override
        public boolean isSynchronizationActive( )
        {
            return true;
        }

        @Override
        public TransactionSynchronizationContext registerSynchronization( TransactionSynchronizationContext context ) throws SQLException
        {
            context.complete( containerConnection( ), false );
            return context;
        }
    }
}
