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
package fr.paris.lutece.portal.service.security;

import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.ReflectionTestUtils;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * This class tests the class fr.paris.lutece.portal.service.SecurityService
 */
public class SecurityServiceTest extends LuteceTestCase
{
    /**
     * Login User fail test
     * 
     * @throws LoginException
     */
	@Test
    public void testLoginUserFail( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        String strUserName = "";
        String strPassword = "";

        try
        {
            SecurityService securityService = SecurityService.getInstance( );
            MokeLuteceAuthentication mockLuteceAuthentication = new MokeLuteceAuthentication( );
            ReflectionTestUtils.setField( securityService, "_authenticationService", mockLuteceAuthentication );

            try ( fr.paris.lutece.portal.service.init.LogCapture log = new fr.paris.lutece.portal.service.init.LogCapture( "lutece.security" ) )
            {
                assertThrows( FailedLoginException.class, ( ) -> securityService.loginUser( request, strUserName, strPassword ) );
                assertEquals( 1, log.messages( org.apache.logging.log4j.Level.WARN ).stream( )
                        .filter( line -> line.startsWith( "Request refused: event=login.failed reason=invalid_credentials account=- " ) ).count( ) );
            }

            securityService.loginUser( request, strUserName, strPassword );

            // FailedLoginException should be thrown before this assertion
            assertTrue( false );
        }
        catch( LoginException e )
        {
            assertEquals( e.getClass( ), FailedLoginException.class );
        }
        catch( NullPointerException e )
        {
            assertTrue( false );
        }
        catch( LoginRedirectException e )
        {
            assertTrue( false );
        }
    }

    /**
     * Login User success test
     *
     * @throws LoginException
     */
	@Test
    public void testLoginUserSuccess( ) throws LoginException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strUserName = "admin";
        String strPassword = "adminadmin";
        String sessionId = request.getSession( true ).getId( );

        try
        {
            SecurityService securityService = SecurityService.getInstance( );
            MokeLuteceAuthentication mockLuteceAuthentication = new MokeLuteceAuthentication( );
            ReflectionTestUtils.setField( securityService, "_authenticationService", mockLuteceAuthentication );

            securityService.loginUser( request, strUserName, strPassword );

            String newSessionId = request.getSession( true ).getId( );

            // the session gets a new id at login (session fixation): a session id known before the login is no longer valid
            assertFalse( sessionId.contentEquals( newSessionId ) );
        }
        catch( Exception e )
        {
            assertTrue( false );
        }
    }

    /**
     * Registering the user at login gives the session a new id (a session id known before the login is no longer valid); registering the same
     * user again keeps it
     */
    @Test
    public void testRegisterUserRenewsTheSessionId( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strIdBefore = request.getSession( true ).getId( );
        LuteceUser user = new MokeLuteceUser( "session_fixation_user", new MokeLuteceAuthentication( ) );

        SecurityService.getInstance( ).registerUser( request, user );

        String strIdAfter = request.getSession( false ).getId( );
        assertNotEquals( strIdBefore, strIdAfter, "new session id at login" );
        assertSame( user, SecurityService.getInstance( ).getRegisteredUser( request ) );

        SecurityService.getInstance( ).registerUser( request, new MokeLuteceUser( "session_fixation_user", new MokeLuteceAuthentication( ) ) );
        assertEquals( strIdAfter, request.getSession( false ).getId( ), "same user registered again (data refreshed): session id kept" );

        SecurityService.getInstance( ).registerUser( request, new MokeLuteceUser( "another_user", new MokeLuteceAuthentication( ) ) );
        assertNotEquals( strIdAfter, request.getSession( false ).getId( ), "another user: new session id" );
    }
}
