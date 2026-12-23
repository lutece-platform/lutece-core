/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.service.datastore;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.datastore.DataEntityHome;
import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.DAOUtil;
import fr.paris.lutece.util.sql.TransactionManager;

/**
 * Default datastore keys written at the same time by two instances starting on the same database: the first writer wins, the second keeps the
 * stored value, no exception and no error log (LUT-TBD-datastore-race)
 */
public class DatastoreConcurrentInsertTest extends LuteceTestCase
{
    private static final String PREFIX = "core.test.race.";
    private static final String SQL_INSERT = "INSERT INTO core_datastore ( entity_key, entity_value ) VALUES ( ?, ? ) ";
    private static final String SQL_COUNT = "SELECT COUNT(*) FROM core_datastore WHERE entity_key = ?";

    @Test
    public void testDuplicateInsertAtTheDatabaseLevel( )
    {
        // the database-level race: both instances passed the existence check, the second insert hits the primary key
        String strKey = PREFIX + "dao";
        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            assertTrue( insert( strKey, "first" ) );
            assertFalse( insert( strKey, "second" ) );
            assertTrue( capture.getErrors( ).isEmpty( ), "no error log: " + capture.getErrors( ) );
        }
        finally
        {
            DatastoreService.removeData( strKey );
        }
    }

    @Test
    public void testConcurrentInserts( ) throws Exception
    {
        for ( int nRound = 0; nRound < 10; nRound++ )
        {
            String strKey = PREFIX + "concurrent." + nRound;
            int nThreads = 2;
            CyclicBarrier barrier = new CyclicBarrier( nThreads );
            ExecutorService executor = Executors.newFixedThreadPool( nThreads );
            try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
            {
                List<Future<Boolean>> listResults = new ArrayList<>( );
                for ( int i = 0; i < nThreads; i++ )
                {
                    String strValue = "node" + i;
                    listResults.add( executor.submit( ( ) -> {
                        barrier.await( 10, TimeUnit.SECONDS );
                        // the bench race: insert directly, the existence check of both instances having already answered "absent"
                        return insert( strKey, strValue );
                    } ) );
                }
                int nWon = 0;
                for ( Future<Boolean> result : listResults )
                {
                    // no exception in any thread
                    if ( result.get( 30, TimeUnit.SECONDS ) )
                    {
                        nWon++;
                    }
                }
                assertEquals( 1, nWon, "one writer wins" );
                assertEquals( 1, count( strKey ), "one row" );
                assertTrue( capture.getErrors( ).isEmpty( ), "no error log: " + capture.getErrors( ) );
            }
            finally
            {
                executor.shutdownNow( );
                DatastoreService.removeData( strKey );
            }
        }
    }

    @Test
    public void testConcurrentServiceInserts( ) throws Exception
    {
        String strKey = PREFIX + "service";
        CyclicBarrier barrier = new CyclicBarrier( 2 );
        ExecutorService executor = Executors.newFixedThreadPool( 2 );
        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            Future<Boolean> first = executor.submit( ( ) -> {
                barrier.await( 10, TimeUnit.SECONDS );
                return DatastoreService.insertInstanceDataValueIfAbsent( strKey, "node1" );
            } );
            Future<Boolean> second = executor.submit( ( ) -> {
                barrier.await( 10, TimeUnit.SECONDS );
                return DatastoreService.insertInstanceDataValueIfAbsent( strKey, "node2" );
            } );
            boolean bFirst = first.get( 30, TimeUnit.SECONDS );
            boolean bSecond = second.get( 30, TimeUnit.SECONDS );
            assertTrue( bFirst ^ bSecond, "one writer wins" );
            assertEquals( bFirst ? "node1" : "node2", DatastoreService.getInstanceDataValue( strKey, null ) );
            assertTrue( capture.getErrors( ).isEmpty( ), "no error log: " + capture.getErrors( ) );
        }
        finally
        {
            executor.shutdownNow( );
            DatastoreService.removeInstanceData( strKey );
        }
    }

    @Test
    public void testAdminValueNeverOverwritten( )
    {
        String strKey = PREFIX + "admin";
        try
        {
            DatastoreService.setInstanceDataValue( strKey, "set by an admin" );
            assertFalse( DatastoreService.insertInstanceDataValueIfAbsent( strKey, "default" ) );
            assertEquals( "set by an admin", DatastoreService.getInstanceDataValue( strKey, null ) );
        }
        finally
        {
            DatastoreService.removeInstanceData( strKey );
        }
    }

    @Test
    public void testDuplicateInsertInATransaction( )
    {
        // the violation is returned as false in a Lutece transaction too (no savepoint: on PostgreSQL it would abort the transaction, HSQLDB goes on)
        String strKey = PREFIX + "transaction";
        String strOther = PREFIX + "transaction.other";
        try
        {
            assertTrue( insert( strKey, "first" ) );
            TransactionManager.beginTransaction( null );
            try
            {
                assertFalse( insert( strKey, "second" ) );
                assertTrue( insert( strOther, "after the violation" ) );
                TransactionManager.commitTransaction( null );
            }
            catch( RuntimeException e )
            {
                TransactionManager.rollBack( null, e );
                throw e;
            }
            assertEquals( "first", DataEntityHome.findByPrimaryKey( strKey ).getValue( ) );
            assertEquals( "after the violation", DataEntityHome.findByPrimaryKey( strOther ).getValue( ) );
        }
        finally
        {
            DatastoreService.removeData( strKey );
            DatastoreService.removeData( strOther );
        }
    }

    @Test
    public void testOtherErrorsStillThrown( )
    {
        // only an integrity constraint violation is expected: a wrong statement is still an error
        try ( DAOUtil daoUtil = new DAOUtil( "INSERT INTO core_datastore_missing ( entity_key ) VALUES ( ? )" ) )
        {
            daoUtil.setString( 1, "x" );
            assertThrows( RuntimeException.class, daoUtil::executeUpdateUnlessConstraintViolation );
        }
        catch( RuntimeException e )
        {
            // the statement may already fail when prepared: an error as well
            assertFalse( DAOUtil.isIntegrityConstraintViolation( e ) );
        }
    }

    private static boolean insert( String strKey, String strValue )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT ) )
        {
            daoUtil.setString( 1, strKey );
            daoUtil.setString( 2, strValue );
            return daoUtil.executeUpdateUnlessConstraintViolation( );
        }
    }

    private static int count( String strKey )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_COUNT ) )
        {
            daoUtil.setString( 1, strKey );
            daoUtil.executeQuery( );
            daoUtil.next( );
            return daoUtil.getInt( 1 );
        }
    }
}
