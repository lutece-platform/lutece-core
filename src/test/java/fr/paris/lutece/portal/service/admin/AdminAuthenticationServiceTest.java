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

import javax.security.auth.login.LoginException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * Tests of {@link AdminAuthenticationService}
 */
public class AdminAuthenticationServiceTest extends LuteceTestCase
{
    private @Inject IPasswordFactory _passwordFactory;
    private AdminUser _user;

    @BeforeEach
    public void setUp( )
    {
        _user = AdminUserTestUtils.createUser( _passwordFactory, 0 );
    }

    @AfterEach
    public void tearDown( )
    {
        AdminUserTestUtils.removeUser( _user );
    }

    @Test
    public void testLoginUserRenewsSessionId( ) throws LoginException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strSessionId = request.getSession( true ).getId( );

        AdminAuthenticationService.getInstance( ).loginUser( request, _user.getAccessCode( ), AdminUserTestUtils.PASSWORD );

        assertNotEquals( strSessionId, request.getSession( false ).getId( ) );
        assertNotNull( AdminUserService.getAdminUser( request ) );
    }

    /**
     * The user of the external authentication is the user of the session when its access code resolves to it, whatever its case where the access
     * codes are compared without case; another access code is another user
     */
    @Test
    public void testIsSameUser( )
    {
        AdminUser external = new AdminUser( );
        external.setAccessCode( _user.getAccessCode( ) );
        assertTrue( AdminAuthenticationService.isSameUser( external, _user ) );

        external.setAccessCode( _user.getAccessCode( ) + "_other" );
        assertFalse( AdminAuthenticationService.isSameUser( external, _user ) );

        // on HSQLDB the access codes are compared with case: another case is another (unknown) user
        external.setAccessCode( _user.getAccessCode( ).toUpperCase( ) );
        assertFalse( AdminAuthenticationService.isSameUser( external, _user ) );
    }
}
