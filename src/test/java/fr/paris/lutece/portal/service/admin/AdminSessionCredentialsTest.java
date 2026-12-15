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
package fr.paris.lutece.portal.service.admin;

import java.security.SecureRandom;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.PasswordUpdateMode;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

/**
 * The back office session of an administrator ends when his password changes or his account is removed after the login
 */
public class AdminSessionCredentialsTest extends LuteceTestCase
{
    private @Inject IPasswordFactory _passwordFactory;

    private LuteceDefaultAdminUser createUser( )
    {
        String strName = "user" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( strName, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( _passwordFactory.getPasswordFromCleartext( "Pa55word!" ) );
        user.setFirstName( strName );
        user.setLastName( strName );
        user.setEmail( "" );
        user.setStatus( AdminUser.ACTIVE_CODE );
        AdminUserHome.create( user );
        return user;
    }

    @Test
    public void testSessionEndsWhenThePasswordChanges( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ), "signed in" );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ), "still signed in on the next request" );

            // the password is changed elsewhere (another session, another administrator)
            LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
            stored.setPassword( _passwordFactory.getPasswordFromCleartext( "Pa55word!_new" ) );
            AdminUserHome.update( stored, PasswordUpdateMode.UPDATE );

            assertThrows( UserNotSignedException.class, ( ) -> AdminAuthenticationService.getInstance( ).getRemoteUser( request ) );
            assertNull( AdminUserService.getAdminUser( request ), "user removed from the session" );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenTheAccountIsRemoved( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
        assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ) );

        AdminUserHome.remove( user.getUserId( ) );

        assertThrows( UserNotSignedException.class, ( ) -> AdminAuthenticationService.getInstance( ).getRemoteUser( request ) );
    }

    @Test
    public void testSessionKeptWhenOtherDataChange( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
            LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
            stored.setLastName( "renamed" );
            AdminUserHome.update( stored, PasswordUpdateMode.IGNORE );

            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ), "still signed in" );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * Through the authentication filter (default module), a back office page asked by a session opened before the password change is not
     * served
     */
    @Test
    public void testFilterRefusesTheSessionAfterAPasswordChange( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setServletPath( "/jsp/admin/AdminMenu.jsp" );
            AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
            fr.paris.lutece.portal.web.user.AuthenticationFilter filter = new fr.paris.lutece.portal.web.user.AuthenticationFilter( );
            boolean [ ] chained = {
                    false
            };
            filter.doFilter( request, new fr.paris.lutece.test.mocks.MockHttpServletResponse( ), ( req, resp ) -> chained [0] = true );
            assertTrue( chained [0], "page served before the change" );

            LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
            stored.setPassword( _passwordFactory.getPasswordFromCleartext( "Pa55word!_new" ) );
            AdminUserHome.update( stored, PasswordUpdateMode.UPDATE );

            chained [0] = false;
            // next page of the same session
            filter.doFilter( request, new fr.paris.lutece.test.mocks.MockHttpServletResponse( ), ( req, resp ) -> chained [0] = true );
            assertFalse( chained [0], "page not served after the change" );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * Opens a session for the user, applies a change, and checks that the next request of the session is refused
     */
    private void assertSessionEndsAfter( LuteceDefaultAdminUser user, Runnable change ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
        assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ), "signed in" );
        assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( request ), "still signed in on the next request" );

        change.run( );

        assertThrows( UserNotSignedException.class, ( ) -> AdminAuthenticationService.getInstance( ).getRemoteUser( request ) );
    }

    @Test
    public void testSessionEndsWhenTheAccountIsDisabled( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            // status changed from the list of the users
            assertSessionEndsAfter( user, ( ) -> {
                AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
                stored.setStatus( AdminUser.NOT_ACTIVE_CODE );
                AdminUserHome.update( stored );
            } );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenTheAccountExpires( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            // account lifetime daemon
            assertSessionEndsAfter( user, ( ) -> AdminUserHome.updateUserStatusIfLower( user.getUserId( ), AdminUser.EXPIRED_CODE ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenTheLevelChanges( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            assertSessionEndsAfter( user, ( ) -> {
                LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
                stored.setUserLevel( stored.getUserLevel( ) + 1 );
                AdminUserHome.update( stored, PasswordUpdateMode.IGNORE );
            } );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenARightIsWithdrawn( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        AdminUserHome.createRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" );
        try
        {
            assertSessionEndsAfter( user, ( ) -> AdminUserHome.removeRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" ) );
        }
        finally
        {
            AdminUserHome.removeAllRightsForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenARoleIsWithdrawn( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        AdminUserHome.createRoleForUser( user.getUserId( ), "all_site_manager" );
        try
        {
            assertSessionEndsAfter( user, ( ) -> AdminUserHome.removeRoleForUser( user.getUserId( ), "all_site_manager" ) );
        }
        finally
        {
            AdminUserHome.removeAllRolesForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    @Test
    public void testSessionEndsWhenAWorkgroupIsWithdrawn( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup workgroup = new fr.paris.lutece.portal.business.workgroup.AdminWorkgroup( );
        workgroup.setKey( "junitwg" + Math.abs( new SecureRandom( ).nextInt( ) ) );
        workgroup.setDescription( "junit" );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.create( workgroup );
        AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.addUserForWorkgroup( stored, workgroup.getKey( ) );
        try
        {
            assertSessionEndsAfter( user,
                    ( ) -> fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeUserFromWorkgroup( stored, workgroup.getKey( ) ) );
        }
        finally
        {
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.remove( workgroup.getKey( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * An administrator who joins then leaves a workgroup in his own requests keeps his session; an addition made by someone else keeps it
     * too (taken at the next login); the withdrawal of a right the session holds, made by someone else, ends it
     */
    @Test
    public void testOwnChangeKeepsTheSession( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        AdminUserHome.createRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup workgroup = newWorkgroup( "junitown" );
        AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
        fr.paris.lutece.portal.web.user.AuthenticationFilter filter = new fr.paris.lutece.portal.web.user.AuthenticationFilter( );
        try
        {
            MockHttpServletRequest request = session( stored );
            assertTrue( pass( filter, request,
                    ( req, resp ) -> fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.addUserForWorkgroup( stored, workgroup.getKey( ) ) ) );
            assertTrue( pass( filter, request, null ), "own addition: the session goes on" );
            // the workgroup creation screen adds the new workgroup to the list of the session, after the own change of a former request
            AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).getUserWorkgroups( ).add( workgroup.getKey( ) );
            assertTrue( pass( filter, request,
                    ( req, resp ) -> fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeUserFromWorkgroup( stored, workgroup.getKey( ) ) ) );
            assertTrue( pass( filter, request, null ), "own withdrawal: the session goes on" );

            // additions made by someone else
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.addUserForWorkgroup( stored, workgroup.getKey( ) );
            AdminUserHome.createRightForUser( user.getUserId( ), "CORE_ADMIN_SITE" );
            assertTrue( pass( filter, request, null ), "addition by someone else: the session goes on" );
            assertFalse( AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).checkRight( "CORE_ADMIN_SITE" ),
                    "the added right is taken at the next login" );

            // withdrawal by someone else of a right the session holds
            AdminUserHome.removeRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" );
            assertFalse( pass( filter, request, null ), "withdrawal by someone else: the session ends" );
        }
        finally
        {
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.remove( workgroup.getKey( ) );
            AdminUserHome.removeAllRightsForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * A role replaced by another one, by someone else, ends the session (the session holds the withdrawn role)
     */
    @Test
    public void testReplacedRoleEndsTheSession( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        AdminUserHome.createRoleForUser( user.getUserId( ), "all_site_manager" );
        try
        {
            assertSessionEndsAfter( user, ( ) -> {
                AdminUserHome.removeRoleForUser( user.getUserId( ), "all_site_manager" );
                AdminUserHome.createRoleForUser( user.getUserId( ), "theme_manager" );
            } );
        }
        finally
        {
            AdminUserHome.removeAllRolesForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * A second login of the same account (another browser) does not end the first session, even after the cache of the fingerprints is
     * emptied
     */
    @Test
    public void testSecondLoginKeepsTheFirstSession( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            MockHttpServletRequest first = new MockHttpServletRequest( );
            first.setMethod( "POST" );
            AdminAuthenticationService.getInstance( ).loginUser( first, user.getAccessCode( ), "Pa55word!" );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( first ), "first session" );

            MockHttpServletRequest second = new MockHttpServletRequest( );
            second.setMethod( "POST" );
            AdminAuthenticationService.getInstance( ).loginUser( second, user.getAccessCode( ), "Pa55word!" );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( second ), "second session" );

            AdminUserCredentialsService.instance( ).invalidateAll( );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( first ), "first session still open" );
            assertNotNull( AdminAuthenticationService.getInstance( ).getRemoteUser( second ), "second session still open" );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * An account shipped like admin (password valid until 1980) must change its password at its first login
     */
    @Test
    public void testExpiredShippedPasswordForcesTheChange( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        try
        {
            LuteceDefaultAdminUser stored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
            stored.setPasswordMaxValidDate( java.sql.Timestamp.valueOf( "1980-01-01 00:00:00" ) );
            stored.setPasswordReset( false );
            AdminUserHome.update( stored, PasswordUpdateMode.IGNORE );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setMethod( "POST" );
            AdminAuthenticationService.getInstance( ).loginUser( request, user.getAccessCode( ), "Pa55word!" );

            assertTrue( AdminUserHome.findUserByLogin( user.getAccessCode( ) ).isPasswordReset( ), "change of the password required" );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    private static boolean pass( fr.paris.lutece.portal.web.user.AuthenticationFilter filter, MockHttpServletRequest request,
            jakarta.servlet.FilterChain inner ) throws Exception
    {
        boolean [ ] chained = {
                false
        };
        filter.doFilter( request, new fr.paris.lutece.test.mocks.MockHttpServletResponse( ), ( req, resp ) -> {
            chained [0] = true;
            if ( inner != null )
            {
                inner.doFilter( req, resp );
            }
        } );
        return chained [0];
    }

    /**
     * The other sessions of an administrator go on after a change of his own account made in one of them (several browsers, workers sharing
     * an account), but not after a change of his own password
     */
    @Test
    public void testOtherSessionsGoOnAfterOwnChangesButNotOwnPassword( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        AdminUserHome.createRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup workgroup = newWorkgroup( "junitoth" );
        AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
        fr.paris.lutece.portal.web.user.AuthenticationFilter filter = new fr.paris.lutece.portal.web.user.AuthenticationFilter( );
        try
        {
            MockHttpServletRequest first = session( stored );
            MockHttpServletRequest second = session( stored );

            // own change in the first session (creating a workgroup adds the creator)
            assertTrue( pass( filter, first,
                    ( req, resp ) -> fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.addUserForWorkgroup( stored, workgroup.getKey( ) ) ) );
            assertTrue( pass( filter, first, null ), "first session goes on" );
            assertTrue( pass( filter, second, null ), "second session goes on" );

            // own password change in the first session: the second session ends, the first goes on
            assertTrue( pass( filter, first, ( req, resp ) -> {
                LuteceDefaultAdminUser withPassword = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
                withPassword.setPassword( _passwordFactory.getPasswordFromCleartext( "Pa55word!_own" ) );
                AdminUserHome.update( withPassword, PasswordUpdateMode.UPDATE );
            } ) );
            assertTrue( pass( filter, first, null ), "the session that changed the password goes on" );
            assertFalse( pass( filter, second, null ), "the other session ends after a change of the password" );

            // withdrawal by someone else of a right held since the login: the first session ends too
            AdminUserHome.removeRightForUser( user.getUserId( ), "CORE_USERS_MANAGEMENT" );
            assertFalse( pass( filter, first, null ), "withdrawal by another administrator: the session ends" );
        }
        finally
        {
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.remove( workgroup.getKey( ) );
            AdminUserHome.removeAllRightsForUser( user.getUserId( ) );
            AdminUserTestUtils.removeUser( user );
        }
    }

    private static fr.paris.lutece.portal.business.workgroup.AdminWorkgroup newWorkgroup( String strPrefix )
    {
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup workgroup = new fr.paris.lutece.portal.business.workgroup.AdminWorkgroup( );
        workgroup.setKey( strPrefix + Math.abs( new SecureRandom( ).nextInt( ) ) );
        workgroup.setDescription( "junit" );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.create( workgroup );
        return workgroup;
    }

    private static MockHttpServletRequest session( AdminUser user ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServletPath( "/jsp/admin/AdminMenu.jsp" );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        return request;
    }

    private static Runnable join( AdminUser user, String strWorkgroup, java.util.concurrent.CyclicBarrier barrier )
    {
        return ( ) -> {
            try
            {
                barrier.await( );
            }
            catch( Exception e )
            {
                throw new IllegalStateException( e );
            }
            fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.addUserForWorkgroup( user, strWorkgroup );
        };
    }

    /**
     * Sessions of one account working in parallel (e2e workers): own changes made at the same time, a request of a session sent while
     * another one changes the account, and own withdrawals keep all the sessions; a session holding a workgroup another session of the
     * account withdrew ends
     */
    @Test
    public void testParallelSessionsOfOneAccount( ) throws Exception
    {
        LuteceDefaultAdminUser user = createUser( );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup wg1 = newWorkgroup( "junitc1" );
        fr.paris.lutece.portal.business.workgroup.AdminWorkgroup wg2 = newWorkgroup( "junitc2" );
        AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
        fr.paris.lutece.portal.web.user.AuthenticationFilter filter = new fr.paris.lutece.portal.web.user.AuthenticationFilter( );
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool( 3 );
        try
        {
            MockHttpServletRequest s1 = session( stored );
            MockHttpServletRequest s2 = session( stored );
            MockHttpServletRequest s3 = session( stored );

            // s1 and s2 join a workgroup each at the same time, s3 sends a request meanwhile
            java.util.concurrent.CyclicBarrier barrier = new java.util.concurrent.CyclicBarrier( 2 );
            Runnable r1 = join( stored, wg1.getKey( ), barrier );
            Runnable r2 = join( stored, wg2.getKey( ), barrier );
            java.util.concurrent.Future<Boolean> f1 = executor.submit( ( ) -> pass( filter, s1, ( req, resp ) -> r1.run( ) ) );
            java.util.concurrent.Future<Boolean> f2 = executor.submit( ( ) -> pass( filter, s2, ( req, resp ) -> r2.run( ) ) );
            java.util.concurrent.Future<Boolean> f3 = executor.submit( ( ) -> pass( filter, s3, null ) );
            assertTrue( f1.get( ) && f2.get( ) && f3.get( ) );

            // a new login holds both workgroups
            MockHttpServletRequest s4 = session( AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );

            // s1 leaves its workgroup: no other session of the first logins held it
            assertTrue( pass( filter, s1,
                    ( req, resp ) -> fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeUserFromWorkgroup( stored, wg1.getKey( ) ) ) );
            assertTrue( pass( filter, s1, null ), "s1 after its own withdrawal" );
            assertTrue( pass( filter, s2, null ), "s2" );
            assertTrue( pass( filter, s3, null ), "s3" );
            assertFalse( pass( filter, s4, null ), "s4 held the workgroup s1 left" );
        }
        finally
        {
            executor.shutdownNow( );
            for ( fr.paris.lutece.portal.business.workgroup.AdminWorkgroup wg : java.util.List.of( wg1, wg2 ) )
            {
                fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.removeAllUsersForWorkgroup( wg.getKey( ) );
                fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome.remove( wg.getKey( ) );
            }
            AdminUserTestUtils.removeUser( user );
        }
    }
}
