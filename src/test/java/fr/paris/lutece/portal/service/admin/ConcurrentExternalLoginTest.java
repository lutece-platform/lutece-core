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
package fr.paris.lutece.portal.service.admin;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.security.SecureRandom;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.authentication.AdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.http.SessionLock;
import fr.paris.lutece.util.http.SharedSession;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

/**
 * Simultaneous requests of one back office session when the user signs in
 */
public class ConcurrentExternalLoginTest extends LuteceTestCase
{
    private static final int ROUNDS = 20;
    private static final String ACCESS_LOGGER = "lutece.accessLogger.BO";
    private static final String ACTION_LOGIN = "user.loginAdminUser";
    private static final String ACTION_LOGOUT = "user.logoutAdminUser";
    private static final String HEADER_USER = "test-user";
    private static final String PASSWORD = "Pa55word!";
    private @Inject IPasswordFactory _passwordFactory;
    private LuteceDefaultAdminUser _user;
    private LuteceDefaultAdminUser _otherUser;
    private Object _previousAuthentication;

    @BeforeEach
    protected void createUsers( ) throws Exception
    {
        _previousAuthentication = authenticationField( ).get( null );
        _user = createUser( );
        _otherUser = createUser( );
    }

    @AfterEach
    protected void removeUsers( ) throws Exception
    {
        authenticationField( ).set( null, _previousAuthentication );
        AdminUserTestUtils.removeUser( _user );
        AdminUserTestUtils.removeUser( _otherUser );
    }

    /**
     * One request opens the session, with one access log line; the others go on with the user
     */
    @Test
    public void testOneSignInForSimultaneousRequests( ) throws Exception
    {
        external( request -> _user.getAccessCode( ) );
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );
            try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
            {
                assertOpenedOnce( SharedSession.simultaneously( this::remoteUserId, session ), _user );
                assertEquals( 1, countLines( log, ACTION_LOGIN, _user ) );
                assertEquals( 0, countLines( log, ACTION_LOGOUT, _user ) );
            }
            assertRenewed( session, 1 );
            assertRegistered( session, _user );
        }
        assertNotNull( AdminUserHome.findUserByLogin( _user.getAccessCode( ) ).getDateLastLogin( ) );
    }

    /**
     * The external user changed: one new id, one logout line and one login line
     */
    @Test
    public void testExternalUserChanged( ) throws Exception
    {
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );
            AdminAuthenticationService.getInstance( ).registerUser( session.request( ), AdminUserHome.findByPrimaryKey( _user.getUserId( ) ) );
            session.resetRenewals( );
            external( request -> _otherUser.getAccessCode( ) );
            try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
            {
                assertOpenedOnce( SharedSession.simultaneously( this::remoteUserId, session ), _otherUser );
                assertEquals( 1, countLines( log, ACTION_LOGOUT, _user ) );
                assertEquals( 1, countLines( log, ACTION_LOGIN, _otherUser ) );
            }
            assertRenewed( session, 1 );
            assertRegistered( session, _otherUser );
        }
    }

    /**
     * No user is known, in the session or outside: refused, without a new id
     */
    @Test
    public void testNoExternalUser( ) throws Exception
    {
        external( request -> null );
        SharedSession session = new SharedSession( );

        List<Object> listResults = SharedSession.simultaneously( this::remoteUserId, session );

        assertTrue( listResults.stream( ).allMatch( UserNotSignedException.class::isInstance ), listResults.toString( ) );
        assertEquals( 0, session.renewals( ) );
        assertTrue( session.isStored( ) );
    }

    /**
     * While a request signs the user in, another one with the same session id and without external user is refused, without another new id
     */
    @Test
    public void testNoExternalUserDuringASignIn( ) throws Exception
    {
        external( request -> request.getHeader( HEADER_USER ) );
        AtomicInteger counter = new AtomicInteger( );
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );

            List<Object> listResults = SharedSession.simultaneously( request -> {
                if ( counter.getAndIncrement( ) % 2 == 0 )
                {
                    request.addHeader( HEADER_USER, _user.getAccessCode( ) );
                    return remoteUserId( request );
                }
                try
                {
                    return "accepted " + remoteUserId( request );
                }
                catch( UserNotSignedException | AccessDeniedException e )
                {
                    return "refused";
                }
            }, session );

            assertTrue( listResults.stream( ).noneMatch( IllegalStateException.class::isInstance ), listResults.toString( ) );
            assertTrue( listResults.stream( ).noneMatch( result -> result.toString( ).startsWith( "accepted" ) ), listResults.toString( ) );
            boolean bSignedIn = listResults.stream( ).anyMatch( UserNotSignedException.class::isInstance );
            assertRenewed( session, bSignedIn ? 1 : 0 );
        }
    }

    /**
     * A user known outside but not in Lutece is refused, whatever the number of requests
     */
    @Test
    public void testRefusedExternalUser( ) throws Exception
    {
        external( request -> "unknown" );
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );

            List<Object> listResults = SharedSession.simultaneously( this::remoteUserId, session );

            assertTrue( listResults.stream( ).allMatch( AccessDeniedException.class::isInstance ), listResults.toString( ) );
            assertTrue( session.isStored( ) );
            assertNull( AdminAuthenticationService.getInstance( ).getRegisteredUser( session.request( ) ) );
        }
    }

    /**
     * A request that is refused does not wait for the sign-in of another one: without external user, and with a user that has no account
     */
    @Test
    public void testRefusalWithoutWaiting( ) throws Exception
    {
        external( request -> request.getHeader( HEADER_USER ) );
        MockHttpServletRequest withoutUser = new SharedSession( ).request( );
        MockHttpServletRequest unknownUser = new SharedSession( ).request( );
        unknownUser.addHeader( HEADER_USER, "unknown" );

        assertRefusedWhileLocked( UserNotSignedException.class, withoutUser );
        assertRefusedWhileLocked( AccessDeniedException.class, unknownUser );
    }

    /**
     * The external user changed for one that has no account: refused, and the session has no user any more
     */
    @Test
    public void testExternalUserChangedForARefusedOne( ) throws Exception
    {
        external( request -> request.getHeader( HEADER_USER ) );
        SharedSession session = new SharedSession( );
        AdminAuthenticationService.getInstance( ).registerUser( session.request( ), _user );
        MockHttpServletRequest request = session.request( );
        request.addHeader( HEADER_USER, "unknown" );

        assertThrows( AccessDeniedException.class, ( ) -> remoteUserId( request ) );
        assertNull( AdminAuthenticationService.getInstance( ).getRegisteredUser( session.request( ) ) );
    }

    /**
     * Two sessions may share a lock: each one gets its user and one new id
     */
    @Test
    public void testTwoSessionsWithTheSameLock( ) throws Exception
    {
        SharedSession first = new SharedSession( );
        int nId = 0;
        while ( SessionLock.of( first.request( "session" + nId ) ) != SessionLock.of( first.request( ) ) )
        {
            nId++;
        }
        SharedSession second = new SharedSession( "session" + nId );
        external( request -> request.getRequestedSessionId( ).startsWith( "session" ) ? _otherUser.getAccessCode( ) : _user.getAccessCode( ) );

        List<Object> listResults = SharedSession.simultaneously( this::remoteUserId, first, second );

        int nHalf = listResults.size( ) / 2;
        assertOpenedOnce( listResults.subList( 0, nHalf ), _user );
        assertOpenedOnce( listResults.subList( nHalf, listResults.size( ) ), _otherUser );
        assertRenewed( first, 1 );
        assertRenewed( second, 1 );
        assertRegistered( first, _user );
        assertRegistered( second, _otherUser );
    }

    /**
     * The login form sent several times: each one is a sign-in, with its new id
     */
    @Test
    public void testSimultaneousLoginForms( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        authentication( false, null );

        List<Object> listResults = SharedSession.simultaneously( request -> login( request, _user ), session );

        assertTrue( listResults.stream( ).allMatch( "signed in"::equals ), listResults.toString( ) );
        assertRenewed( session, listResults.size( ) );
        assertRegistered( session, _user );
    }

    /**
     * The login form filled with another account in the same session: a new id, and the new account is in the session
     */
    @Test
    public void testSecondLoginWithAnotherAccount( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        login( session.request( ), _user );
        assertRegistered( session, _user );
        String strId = session.id( );

        MockHttpServletRequest request = session.request( strId );
        assertEquals( _user.getUserId( ), AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).getUserId( ) );
        login( request, _otherUser );

        assertNotEquals( strId, session.id( ) );
        assertRenewed( session, 2 );
        assertRegistered( session, _otherUser );
        assertEquals( _otherUser.getUserId( ), AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).getUserId( ) );
        assertEquals( _otherUser.getUserId( ), AdminAuthenticationService.getInstance( ).getRemoteUser( session.request( ) ).getUserId( ) );
    }

    /**
     * The request finds no session: one is created, and the user is registered in it once it has its new id
     */
    @Test
    public void testSessionCreatedDuringTheExternalSignIn( ) throws Exception
    {
        external( request -> _user.getAccessCode( ) );
        MockHttpServletRequest request = SharedSession.requestWithoutSession( "requested" );

        assertThrows( UserNotSignedException.class, ( ) -> remoteUserId( request ) );

        assertNotEquals( "requested", request.getSession( false ).getId( ) );
        assertEquals( _user.getUserId( ), remoteUserId( request ) );
    }

    /**
     * Same case with the login form
     */
    @Test
    public void testSessionCreatedDuringTheLogin( ) throws Exception
    {
        MockHttpServletRequest request = SharedSession.requestWithoutSession( "requested" );

        login( request, _user );

        assertNotEquals( "requested", request.getSession( false ).getId( ) );
        assertEquals( _user.getUserId( ), AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).getUserId( ) );
    }

    /**
     * Without an external user, no session is created
     */
    @Test
    public void testNoSessionWithoutExternalUser( ) throws Exception
    {
        external( request -> null );
        MockHttpServletRequest request = SharedSession.requestWithoutSession( "requested" );

        assertThrows( UserNotSignedException.class, ( ) -> remoteUserId( request ) );

        assertNull( request.getSession( false ) );
    }

    private Object login( MockHttpServletRequest request, AdminUser user ) throws Exception
    {
        AdminAuthenticationService.getInstance( ).loginUser( request, user.getAccessCode( ), PASSWORD );
        return "signed in";
    }

    private Object remoteUserId( MockHttpServletRequest request ) throws Exception
    {
        return AdminAuthenticationService.getInstance( ).getRemoteUser( request ).getUserId( );
    }

    /** one request opened the session (it is sent to the message of a new session), the others have the user */
    private static void assertOpenedOnce( List<Object> listResults, AdminUser user )
    {
        assertEquals( 1, listResults.stream( ).filter( UserNotSignedException.class::isInstance ).count( ), listResults.toString( ) );
        assertEquals( listResults.size( ) - 1, listResults.stream( ).filter( result -> result.equals( user.getUserId( ) ) ).count( ), listResults.toString( ) );
    }

    private static void assertRenewed( SharedSession session, int nRenewals )
    {
        assertEquals( nRenewals, session.renewals( ) );
        assertEquals( nRenewals == 0, session.isFirstIdValid( ) );
        assertTrue( session.isStored( ) );
    }

    private static void assertRegistered( SharedSession session, AdminUser user )
    {
        assertEquals( user.getUserId( ), AdminAuthenticationService.getInstance( ).getRegisteredUser( session.request( ) ).getUserId( ) );
    }

    private static long countLines( LogCapture log, String strAction, AdminUser user )
    {
        return log.messages( Level.INFO ).stream( ).filter( line -> line.contains( strAction ) && line.contains( user.getAccessCode( ) ) ).count( );
    }

    private LuteceDefaultAdminUser createUser( )
    {
        String strName = "user" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( strName, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( _passwordFactory.getPasswordFromCleartext( PASSWORD ) );
        user.setFirstName( strName );
        user.setLastName( strName );
        user.setEmail( "" );
        user.setStatus( AdminUser.ACTIVE_CODE );
        AdminUserHome.create( user );
        return user;
    }

    private static Field authenticationField( ) throws NoSuchFieldException
    {
        Field field = AdminAuthenticationService.class.getDeclaredField( "_authentication" );
        field.setAccessible( true );
        return field;
    }

    /** an external authentication that gives the access code of each request, null when it knows nobody */
    private static void external( Function<MockHttpServletRequest, String> accessCode ) throws Exception
    {
        authentication( true, accessCode );
    }

    /** an authentication module that accepts any password */
    private static void authentication( boolean bExternal, Function<MockHttpServletRequest, String> accessCode ) throws Exception
    {
        authenticationField( ).set( null, Proxy.newProxyInstance( ConcurrentExternalLoginTest.class.getClassLoader( ), new Class<?> [ ] {
                AdminAuthentication.class
        }, ( proxy, method, args ) -> switch( method.getName( ) )
        {
            case "isExternalAuthentication" -> bExternal;
            case "getHttpAuthenticatedUser" -> user( accessCode.apply( (MockHttpServletRequest) args [0] ) );
            case "login" -> user( (String) args [0] );
            default -> null;
        } ) );
    }

    private static AdminUser user( String strAccessCode )
    {
        return strAccessCode != null ? new LuteceDefaultAdminUser( strAccessCode, new LuteceDefaultAdminAuthentication( ) ) : null;
    }

    private void assertRefusedWhileLocked( Class<? extends Exception> refusal, MockHttpServletRequest request ) throws Exception
    {
        ReentrantLock lock = SessionLock.of( request );
        CountDownLatch locked = new CountDownLatch( 1 );
        CountDownLatch refused = new CountDownLatch( 1 );
        AtomicBoolean refusedInTime = new AtomicBoolean( );
        Thread signIn = new Thread( ( ) -> {
            lock.lock( );
            try
            {
                locked.countDown( );
                refusedInTime.set( refused.await( 5, TimeUnit.SECONDS ) );
            }
            catch( InterruptedException e )
            {
                Thread.currentThread( ).interrupt( );
            }
            finally
            {
                lock.unlock( );
            }
        } );
        signIn.start( );
        locked.await( );
        assertThrows( refusal, ( ) -> remoteUserId( request ) );
        refused.countDown( );
        signIn.join( );
        assertTrue( refusedInTime.get( ), "refused only once the lock is released" );
    }
}
