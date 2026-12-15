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
package fr.paris.lutece.portal.business.user.authentication;

import java.security.SecureRandom;

import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.IAdminUserDAO;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.password.IPassword;
import jakarta.inject.Inject;

public class LuteceDefaultAdminAuthenticationTest extends LuteceTestCase
{
    private static final String PASSWORD = "PASSWORD";
    @Inject
    private IAdminUserDAO adminUserDAO;
    @Inject
    private AdminAuthentication adminAuth;
    @Inject
    private fr.paris.lutece.util.password.IPasswordFactory passwordFactory;

    @Test
    public void testLoginUpgradePassword( )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( new IPassword( )
        {

            @Override
            public boolean isLegacy( )
            {
                return true;
            }

            @Override
            public String getStorableRepresentation( )
            {
                return "PLAINTEXT:" + PASSWORD;
            }

            @Override
            public boolean check( String strCleartextPassword )
            {
                return PASSWORD.equals( strCleartextPassword );
            }
        } );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
        try
        {
            // check that password is legacy
            LuteceDefaultAdminUser defaultAdminUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertNotNull( defaultAdminUser );
            assertTrue( defaultAdminUser.getPassword( ).isLegacy( ) );
            // login
            AdminUser authenticated = adminAuth.login( randomUsername, PASSWORD, new MockHttpServletRequest( ) );
            assertNotNull( authenticated );
            // check that password is not legacy anymore
            LuteceDefaultAdminUser defaultAdminUserAthenticated = adminUserDAO.loadDefaultAdminUser( authenticated.getUserId( ) );
            assertNotNull( defaultAdminUserAthenticated );
            assertFalse( defaultAdminUserAthenticated.getPassword( ).isLegacy( ) );
            // retry login to check that password has not changed
            authenticated = adminAuth.login( randomUsername, PASSWORD, new MockHttpServletRequest( ) );
            assertNotNull( authenticated );
        }
        catch( LoginException e )
        {
            fail( e.getMessage( ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * The right password of an expired or disabled account does not renew its life time (the connection is refused afterwards); an active account is renewed
     */
    @Test
    public void testLoginRenewsOnlyAnActiveAccount( ) throws LoginException
    {
        java.sql.Timestamp past = new java.sql.Timestamp( 1000L );
        // the active account must not be expired before the login by the AccountLifeTimeDaemon, which runs during the tests: it starts
        // with a date in the future, not yet in the alert delay
        java.sql.Timestamp inAWeek = new java.sql.Timestamp( ( ( System.currentTimeMillis( ) / 1000L ) + ( 7L * 24L * 3600L ) ) * 1000L );
        for ( int nStatus : new int [ ] {
                AdminUser.EXPIRED_CODE, AdminUser.NOT_ACTIVE_CODE, AdminUser.ACTIVE_CODE
        } )
        {
            String randomUsername = "user" + new SecureRandom( ).nextLong( );
            LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
            user.setPassword( passwordFactory.getPasswordFromCleartext( PASSWORD ) );
            user.setFirstName( randomUsername );
            user.setLastName( randomUsername );
            user.setStatus( nStatus );
            // no e-mail: no notification
            user.setEmail( "" );
            adminUserDAO.insert( user );
            try
            {
                java.sql.Timestamp initialDate = ( nStatus == AdminUser.ACTIVE_CODE ) ? inAWeek : past;
                AdminUserHome.updateUserExpirationDate( user.getUserId( ), initialDate );

                adminAuth.login( randomUsername, PASSWORD, new MockHttpServletRequest( ) );

                java.sql.Timestamp date = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) ).getAccountMaxValidDate( );
                if ( nStatus == AdminUser.ACTIVE_CODE )
                {
                    assertFalse( initialDate.equals( date ), "an active account is renewed" );
                }
                else
                {
                    assertEquals( past, date, "status " + nStatus );
                }
            }
            finally
            {
                AdminUserTestUtils.removeUser( user );
            }
        }
    }

    @Test
    public void testLoginRefusedOnceTheMaximumNumberOfFailuresIsReached( ) throws LoginException
    {
        String strMaxFailed = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        String strInterval = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        SecureRandom random = new SecureRandom( );
        String strIp = "10." + random.nextInt( 256 ) + "." + random.nextInt( 256 ) + "." + random.nextInt( 256 );
        String randomUsername = "user" + random.nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( PASSWORD ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( "" );
        adminUserDAO.insert( user );
        try
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, "3" );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, "10" );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setRemoteAddr( strIp );

            for ( int i = 0; i < 2; i++ )
            {
                addLoginFailure( randomUsername, strIp );
            }
            assertNotNull( adminAuth.login( randomUsername, PASSWORD, request ), "2 failures out of 3: the login is accepted" );

            addLoginFailure( randomUsername, strIp );
            assertThrows( AccountLockedException.class, ( ) -> adminAuth.login( randomUsername, PASSWORD, request ),
                    "3 failures out of 3: the login is refused" );

            // the failures of the access code from an address lock this pair only: the administrator signs in from another address
            MockHttpServletRequest otherRequest = new MockHttpServletRequest( );
            otherRequest.setRemoteAddr( strIp + "1" );
            assertNotNull( adminAuth.login( randomUsername, PASSWORD, otherRequest ),
                    "3 failures of the access code from another address: the login is accepted" );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, strMaxFailed );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, strInterval );
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * The failures of an access code lock this access code only: another administrator signing in from the same address (proxy, NAT) is
     * not refused while the threshold by address is off (default 0)
     */
    @Test
    public void testFailuresOfAnAccessCodeDoNotLockAnotherAccessCodeFromTheSameAddress( ) throws LoginException
    {
        withLockParameters( "3", "0", ( strIp, strLocked, strOther ) -> {
            for ( int i = 0; i < 3; i++ )
            {
                addLoginFailure( strLocked, strIp );
            }
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setRemoteAddr( strIp );
            assertThrows( AccountLockedException.class, ( ) -> adminAuth.login( strLocked, PASSWORD, request ), "the access code is locked" );
            MockHttpServletRequest otherRequest = new MockHttpServletRequest( );
            otherRequest.setRemoteAddr( strIp );
            assertNotNull( adminAuth.login( strOther, PASSWORD, otherRequest ), "another access code from the same address signs in" );
        } );
    }

    /**
     * When set, the threshold by address locks the address, whatever the access codes tried from it
     */
    @Test
    public void testAddressLockedWhenItsThresholdIsReached( ) throws LoginException
    {
        withLockParameters( "3", "5", ( strIp, strLocked, strOther ) -> {
            for ( int i = 0; i < 5; i++ )
            {
                addLoginFailure( "unknown" + new SecureRandom( ).nextLong( ), strIp );
            }
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setRemoteAddr( strIp );
            assertThrows( AccountLockedException.class, ( ) -> adminAuth.login( strOther, PASSWORD, request ), "5 failures from the address" );
            MockHttpServletRequest otherRequest = new MockHttpServletRequest( );
            otherRequest.setRemoteAddr( strIp + "1" );
            assertNotNull( adminAuth.login( strOther, PASSWORD, otherRequest ), "the same access code from another address signs in" );
        } );
    }

    /**
     * Simultaneous wrong passwords on one access code from one address: no more passwords are checked than the threshold
     */
    @Test
    public void testSimultaneousAttemptsDoNotExceedTheThreshold( ) throws Exception
    {
        withLockParameters( "3", "0", ( strIp, strLocked, strOther ) -> {
            int nAttempts = 12;
            java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool( nAttempts );
            java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch( 1 );
            java.util.List<java.util.concurrent.Future<Class<?>>> results = new java.util.ArrayList<>( );
            try
            {
                for ( int i = 0; i < nAttempts; i++ )
                {
                    results.add( executor.submit( ( ) -> {
                        MockHttpServletRequest request = new MockHttpServletRequest( );
                        request.setRemoteAddr( strIp );
                        start.await( );
                        try
                        {
                            adminAuth.login( strLocked, "wrong" + PASSWORD, request );
                            return null;
                        }
                        catch( LoginException e )
                        {
                            return e.getClass( );
                        }
                    } ) );
                }
                start.countDown( );
                int nChecked = 0;
                for ( java.util.concurrent.Future<Class<?>> result : results )
                {
                    Class<?> outcome = result.get( );
                    assertTrue( outcome == FailedLoginException.class || outcome == AccountLockedException.class, "refused: " + outcome );
                    nChecked += ( outcome == FailedLoginException.class ) ? 1 : 0;
                }
                assertTrue( nChecked <= 3, nChecked + " passwords checked, threshold 3" );
                // all the attempts may be refused when they are all logged before any count: the burst only locks its own pair
                UserLog log = new UserLog( );
                log.setAccessCode( strLocked );
                log.setIpAddress( strIp );
                assertEquals( nChecked, UserLogHome.getLoginErrorsByAccessCodeAndIp( log, 10 ), "one failure logged per password checked" );
            }
            catch( InterruptedException | java.util.concurrent.ExecutionException e )
            {
                throw new IllegalStateException( e );
            }
            finally
            {
                executor.shutdownNow( );
            }
        } );
    }

    /**
     * A successful login is not counted as a failure, a wrong password is counted once
     */
    @Test
    public void testOnlyTheFailuresAreLogged( ) throws LoginException
    {
        withLockParameters( "3", "0", ( strIp, strLocked, strOther ) -> {
            UserLog log = new UserLog( );
            log.setAccessCode( strOther );
            log.setIpAddress( strIp );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setRemoteAddr( strIp );
            assertNotNull( adminAuth.login( strOther, PASSWORD, request ) );
            assertEquals( 0, UserLogHome.getLoginErrorsByAccessCodeAndIp( log, 10 ), "success not logged" );
            assertNull( request.getAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED ) );
            MockHttpServletRequest failed = new MockHttpServletRequest( );
            failed.setRemoteAddr( strIp );
            assertThrows( FailedLoginException.class, ( ) -> adminAuth.login( strOther, "wrong", failed ) );
            assertEquals( 1, UserLogHome.getLoginErrorsByAccessCodeAndIp( log, 10 ), "failure logged once" );
            assertNotNull( failed.getAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED ), "the caller is told the failure is logged" );
        } );
    }

    private interface LockScenario
    {
        void run( String strIp, String strLocked, String strOther ) throws LoginException;
    }

    private void withLockParameters( String strMax, String strMaxIp, LockScenario scenario ) throws LoginException
    {
        String strMaxIpKey = "core.advanced_parameters.access_failures_max_ip";
        String strMaxFailed = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        String strMaxFailedIp = AdminUserService.getSecurityParameter( strMaxIpKey );
        String strInterval = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        SecureRandom random = new SecureRandom( );
        String strIp = "10." + random.nextInt( 256 ) + "." + random.nextInt( 256 ) + "." + random.nextInt( 256 );
        LuteceDefaultAdminUser locked = insertUser( "locked" + random.nextLong( ) );
        LuteceDefaultAdminUser other = insertUser( "other" + random.nextLong( ) );
        try
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, strMax );
            AdminUserService.updateSecurityParameter( strMaxIpKey, strMaxIp );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, "10" );
            scenario.run( strIp, locked.getAccessCode( ), other.getAccessCode( ) );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, strMaxFailed );
            AdminUserService.updateSecurityParameter( strMaxIpKey, strMaxFailedIp == null ? "0" : strMaxFailedIp );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, strInterval );
            AdminUserTestUtils.removeUser( locked );
            AdminUserTestUtils.removeUser( other );
            AdminUserTestUtils.removeConnectionLogsFromAddress( strIp );
        }
    }

    private LuteceDefaultAdminUser insertUser( String strAccessCode )
    {
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( strAccessCode, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( PASSWORD ) );
        user.setFirstName( strAccessCode );
        user.setLastName( strAccessCode );
        user.setEmail( "" );
        adminUserDAO.insert( user );
        return user;
    }

    private static void addLoginFailure( String strAccessCode, String strIp )
    {
        UserLog userLog = new UserLog( );
        userLog.setAccessCode( strAccessCode );
        userLog.setIpAddress( strIp );
        userLog.setDateLogin( new java.sql.Timestamp( System.currentTimeMillis( ) - 60000L ) );
        userLog.setLoginStatus( UserLog.LOGIN_DENIED );
        UserLogHome.addUserLog( userLog );
    }
}
