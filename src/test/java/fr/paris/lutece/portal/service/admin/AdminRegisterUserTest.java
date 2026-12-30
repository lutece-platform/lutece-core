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
package fr.paris.lutece.portal.service.admin;

import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.http.SharedSession;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

/**
 * Session of a back office user registered by {@link AdminAuthenticationService#registerUser}
 */
public class AdminRegisterUserTest extends LuteceTestCase
{
    private static final String ACCESS_LOGGER = "lutece.accessLogger.BO";
    private static final String ACTION_LOGIN = "user.loginAdminUser";
    private static final String ACTION_LOGOUT = "user.logoutAdminUser";
    private static final String RIGHT = "CORE_CACHE_MANAGEMENT";
    private @Inject IPasswordFactory _passwordFactory;
    private AdminUser _user;
    private AdminUser _otherUser;

    @BeforeEach
    protected void createUsers( )
    {
        _user = AdminUserTestUtils.createUser( _passwordFactory, 0 );
        _otherUser = AdminUserTestUtils.createUser( _passwordFactory, 0 );
    }

    @AfterEach
    protected void removeUsers( )
    {
        AdminUserTestUtils.removeUser( _user );
        AdminUserTestUtils.removeUser( _otherUser );
    }

    /**
     * No user in the session: a new id, one login line and the date of the last login
     */
    @Test
    public void testNoUser( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        assertNull( AdminUserHome.findUserByLogin( _user.getAccessCode( ) ).getDateLastLogin( ) );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            register( session.request( ), _user );
            assertEquals( 1, countLines( log, ACTION_LOGIN, _user ) );
            assertEquals( 0, countLines( log, ACTION_LOGOUT, _user ) );
        }
        assertEquals( 1, session.renewals( ) );
        assertFalse( session.isFirstIdValid( ) );
        assertRegistered( session, _user );
        assertNotNull( AdminUserHome.findUserByLogin( _user.getAccessCode( ) ).getDateLastLogin( ) );
    }

    /**
     * The user of the session is registered again, as when an administrator changes its own rights: the same id, no line, the new rights
     */
    @Test
    public void testSameUser( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        register( session.request( ), _user );
        String strId = session.id( );
        AdminUserHome.createRightForUser( _user.getUserId( ), RIGHT );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            register( session.request( strId ), _user );
            assertEquals( 0, countLines( log, ACTION_LOGIN, _user ) );
            assertEquals( 0, countLines( log, ACTION_LOGOUT, _user ) );
        }
        assertEquals( strId, session.id( ) );
        assertTrue( registered( session ).checkRight( RIGHT ) );
    }

    /**
     * The caller gives the user of the session with its access code only: still the same user
     */
    @Test
    public void testSameUserWithItsAccessCodeOnly( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        register( session.request( ), _user );
        session.resetRenewals( );
        AdminUser user = new AdminUser( );
        user.setAccessCode( _user.getAccessCode( ) );

        register( session.request( session.id( ) ), user );

        assertEquals( 0, session.renewals( ) );
        assertRegistered( session, _user );
    }

    /**
     * The update of the user of the session replaces its rights, with the same id and without any line
     */
    @Test
    public void testUpdate( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        register( session.request( ), _user );
        session.resetRenewals( );
        AdminUserHome.createRightForUser( _user.getUserId( ), RIGHT );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            AdminAuthenticationService.getInstance( ).updateRegisteredUser( session.request( session.id( ) ), _user );
            assertEquals( 0, countLines( log, ACTION_LOGIN, _user ) );
        }
        assertEquals( 0, session.renewals( ) );
        assertTrue( registered( session ).checkRight( RIGHT ) );
    }

    /**
     * The update never signs a user in: the session lost its user, or has another one
     */
    @Test
    public void testUpdateDoesNotSignIn( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            AdminAuthenticationService.getInstance( ).updateRegisteredUser( session.request( ), _user );
            assertNull( registered( session ) );
            assertEquals( 0, session.renewals( ) );

            register( session.request( ), _otherUser );
            AdminAuthenticationService.getInstance( ).updateRegisteredUser( session.request( session.id( ) ), _user );
            assertRegistered( session, _otherUser );
            assertEquals( 0, countLines( log, ACTION_LOGIN, _user ) );
        }
    }

    /**
     * Another user is registered: a new id, one logout line and one login line
     */
    @Test
    public void testOtherUser( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        register( session.request( ), _user );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            register( session.request( session.id( ) ), _otherUser );
            assertEquals( 1, countLines( log, ACTION_LOGOUT, _user ) );
            assertEquals( 1, countLines( log, ACTION_LOGIN, _otherUser ) );
        }
        assertEquals( 2, session.renewals( ) );
        assertRegistered( session, _otherUser );
    }

    /**
     * A refused user: the session keeps its id and its user, nothing is written
     */
    @Test
    public void testRefusedUser( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        register( session.request( ), _user );
        String strId = session.id( );
        AdminUser unknown = new AdminUser( );
        unknown.setAccessCode( _user.getAccessCode( ) + "_unknown" );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            assertThrows( AccessDeniedException.class, ( ) -> register( session.request( strId ), unknown ) );
            assertEquals( 0, countLines( log, ACTION_LOGIN, unknown ) );
        }
        assertEquals( strId, session.id( ) );
        assertRegistered( session, _user );
    }

    /**
     * The id of the session cannot be renewed: no user is left in the session, neither the previous one nor the new one
     */
    @Test
    public void testIdNotRenewed( ) throws Exception
    {
        MockHttpServletRequest request = requestWithAFixedId( );
        request.getSession( true ).setAttribute( "lutece_admin_user", _user );
        request.getSession( true ).setAttribute( "lutece_admin_credentials", "credentials of the previous user" );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            assertThrows( IllegalStateException.class, ( ) -> register( request, _otherUser ) );
            assertEquals( 1, countLines( log, ACTION_LOGOUT, _user ) );
            assertEquals( 0, countLines( log, ACTION_LOGIN, _otherUser ) );
        }
        assertNull( AdminAuthenticationService.getInstance( ).getRegisteredUser( request ) );
        assertNull( request.getSession( true ).getAttribute( "lutece_admin_credentials" ) );
    }

    /**
     * Simultaneous requests register the same user: one new id and one login line
     */
    @Test
    public void testSimultaneousRequests( ) throws Exception
    {
        SharedSession session = new SharedSession( );
        try ( LogCapture log = new LogCapture( ACCESS_LOGGER ) )
        {
            List<Object> listResults = SharedSession.simultaneously( request -> {
                register( request, AdminUserHome.findByPrimaryKey( _user.getUserId( ) ) );
                return "registered";
            }, session );
            assertTrue( listResults.stream( ).allMatch( "registered"::equals ), listResults.toString( ) );
            assertEquals( 1, countLines( log, ACTION_LOGIN, _user ) );
        }
        assertEquals( 1, session.renewals( ) );
        assertRegistered( session, _user );
    }

    private static MockHttpServletRequest requestWithAFixedId( )
    {
        return new MockHttpServletRequest( )
        {
            @Override
            public String getRequestedSessionId( )
            {
                return getSession( true ).getId( );
            }

            @Override
            public String changeSessionId( )
            {
                return getSession( true ).getId( );
            }
        };
    }

    private static void register( MockHttpServletRequest request, AdminUser user ) throws Exception
    {
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
    }

    private static AdminUser registered( SharedSession session )
    {
        return AdminAuthenticationService.getInstance( ).getRegisteredUser( session.request( session.id( ) ) );
    }

    private static void assertRegistered( SharedSession session, AdminUser user )
    {
        assertEquals( user.getUserId( ), registered( session ).getUserId( ) );
    }

    private static long countLines( LogCapture log, String strAction, AdminUser user )
    {
        return log.messages( Level.INFO ).stream( ).filter( line -> line.contains( strAction ) && line.contains( user.getAccessCode( ) ) ).count( );
    }
}
