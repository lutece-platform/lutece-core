/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.business.user;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * The unique constraint on the access code of the administrators: two creations of the same access code made at the same time store one user and
 * refuse the other ones with AccessCodeAlreadyUsedException (« access code already used » for the callers), and, where the access codes are
 * compared without case as on the sites (emulated on HSQLDB with VARCHAR_IGNORECASE), « Bob » is refused when « bob » exists.
 */
public class AccessCodeUniqueTest extends LuteceTestCase
{
    private static final int THREADS = 8;
    private static final String SQL_COUNT = "SELECT COUNT(*) FROM core_admin_user WHERE access_code = ? ";
    private static final String SQL_IDS = "SELECT id_user FROM core_admin_user WHERE access_code = ? ";

    private static AdminUser newUser( String strAccessCode, String strEmail )
    {
        AdminUser user = new AdminUser( );
        user.setAccessCode( strAccessCode );
        user.setLastName( strAccessCode );
        user.setFirstName( strAccessCode );
        user.setEmail( strEmail );
        user.setStatus( AdminUser.ACTIVE_CODE );
        user.setLocale( Locale.FRENCH );
        user.setUserLevel( 0 );

        return user;
    }

    private static int count( String strAccessCode )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_COUNT ) )
        {
            daoUtil.setString( 1, strAccessCode );
            daoUtil.executeQuery( );
            daoUtil.next( );

            return daoUtil.getInt( 1 );
        }
    }

    private static void removeUsers( String strAccessCode )
    {
        List<Integer> listIds = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_IDS ) )
        {
            daoUtil.setString( 1, strAccessCode );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listIds.add( daoUtil.getInt( 1 ) );
            }
        }

        for ( int nId : listIds )
        {
            AdminUserHome.remove( nId );
        }
    }

    /**
     * Creations of the same access code at the same time: one user is stored, the other creations are refused cleanly
     */
    @Test
    public void testConcurrentCreationsOfTheSameAccessCode( ) throws Exception
    {
        String strAccessCode = "junit_concurrent_" + System.nanoTime( );
        ExecutorService executor = Executors.newFixedThreadPool( THREADS );
        CountDownLatch start = new CountDownLatch( 1 );
        List<Future<String>> listResults = new ArrayList<>( );

        try
        {
            for ( int i = 0; i < THREADS; i++ )
            {
                String strEmail = strAccessCode + "_" + i + "@lutece.fr";
                listResults.add( executor.submit( ( ) -> {
                    start.await( );
                    try
                    {
                        AdminUserHome.create( newUser( strAccessCode, strEmail ) );

                        return "created";
                    }
                    catch( AccessCodeAlreadyUsedException e )
                    {
                        return "refused";
                    }
                } ) );
            }

            start.countDown( );
            List<String> listOutcomes = new ArrayList<>( );

            for ( Future<String> result : listResults )
            {
                // any other error than the refusal fails the test here
                listOutcomes.add( result.get( 60, TimeUnit.SECONDS ) );
            }

            assertEquals( 1, Collections.frequency( listOutcomes, "created" ), listOutcomes.toString( ) );
            assertEquals( THREADS - 1, Collections.frequency( listOutcomes, "refused" ), listOutcomes.toString( ) );
            assertEquals( 1, count( strAccessCode ), "one user stored" );
        }
        finally
        {
            executor.shutdownNow( );
            removeUsers( strAccessCode );
        }
    }

    /**
     * The modification of an administrator to the access code of another one is refused by the constraint
     */
    @Test
    public void testUpdateToTheAccessCodeOfAnotherUser( )
    {
        String strAccessCode = "junit_update_" + System.nanoTime( );
        AdminUser first = newUser( strAccessCode, strAccessCode + "_1@lutece.fr" );
        AdminUser second = newUser( strAccessCode + "_2", strAccessCode + "_2@lutece.fr" );

        try
        {
            AdminUserHome.create( first );
            AdminUserHome.create( second );
            second.setAccessCode( strAccessCode );

            assertThrows( AccessCodeAlreadyUsedException.class, ( ) -> AdminUserHome.update( second ) );
            assertEquals( strAccessCode + "_2", AdminUserHome.findByPrimaryKey( second.getUserId( ) ).getAccessCode( ) );
        }
        finally
        {
            AdminUserHome.remove( first.getUserId( ) );
            AdminUserHome.remove( second.getUserId( ) );
        }
    }

    /**
     * With the access codes compared without case, « Bob » is refused when « bob » exists, in creation and in modification; an administrator can
     * still change the case of its own access code
     */
    @Test
    public void testAccessCodeDifferingOnlyByCaseIsRefused( )
    {
        String strAccessCode = "junit_case_" + System.nanoTime( );
        AdminUser lower = newUser( strAccessCode, strAccessCode + "_1@lutece.fr" );
        AdminUser other = newUser( strAccessCode + "_other", strAccessCode + "_2@lutece.fr" );
        AccessCodeCaseEmulation.compareWithoutCase( true );

        try
        {
            AdminUserHome.create( lower );
            AdminUserHome.create( other );

            AdminUser upper = newUser( strAccessCode.toUpperCase( Locale.ROOT ), strAccessCode + "_3@lutece.fr" );
            assertThrows( AccessCodeAlreadyUsedException.class, ( ) -> AdminUserHome.create( upper ) );

            other.setAccessCode( strAccessCode.toUpperCase( Locale.ROOT ) );
            assertThrows( AccessCodeAlreadyUsedException.class, ( ) -> AdminUserHome.update( other ) );

            lower.setAccessCode( strAccessCode.toUpperCase( Locale.ROOT ) );
            AdminUserHome.update( lower );
            assertEquals( strAccessCode.toUpperCase( Locale.ROOT ), AdminUserHome.findByPrimaryKey( lower.getUserId( ) ).getAccessCode( ) );
            assertEquals( 1, count( strAccessCode ) );
        }
        finally
        {
            removeUsers( strAccessCode );
            removeUsers( strAccessCode + "_other" );
            AccessCodeCaseEmulation.restore( true );
        }
    }

    /**
     * Another error of the database is not taken for the refusal of the access code
     */
    @Test
    public void testOtherErrorIsNotAnAccessCodeViolation( )
    {
        AppException error = new AppException( "error", new java.sql.SQLException( "integrity constraint violation: NOT NULL check constraint; SYS_CT_10 table: CORE_ADMIN_USER", "23502" ), false );
        assertFalse( AccessCodeAlreadyUsedException.isAccessCodeViolation( error ) );
        assertTrue( AccessCodeAlreadyUsedException.isAccessCodeViolation( new AppException( "error",
                new java.sql.SQLException( "duplicate key value violates unique constraint \"uk_core_admin_user_access_code\"", "23505" ), false ) ) );
        assertTrue( AccessCodeAlreadyUsedException.isAccessCodeViolation( new AppException( "error",
                new java.sql.SQLIntegrityConstraintViolationException( "Duplicate entry 'bob' for key 'uk_core_admin_user_access_code'", "23000", 1062 ), false ) ) );
        assertFalse( AccessCodeAlreadyUsedException.isAccessCodeViolation( new AppException( "error", new java.sql.SQLException( "uk_core_admin_user_access_code", "42000" ), false ) ) );
    }
}
