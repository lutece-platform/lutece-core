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
            AdminUserHome.remove( user.getUserId( ) );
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
            AdminUserHome.remove( user.getUserId( ) );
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
            AdminUserHome.remove( user.getUserId( ) );
        }
    }
}
