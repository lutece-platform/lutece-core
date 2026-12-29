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
package fr.paris.lutece.portal.web.user;

import fr.paris.lutece.portal.service.init.LogCapture;
import org.apache.logging.log4j.Level;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.business.user.IAdminUserDAO;
import fr.paris.lutece.portal.business.user.PasswordUpdateMode;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.mocks.AlternativeMockMailQueue;
import fr.paris.lutece.portal.service.mail.MailItem;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

public class AdminLoginJspBeanTest extends LuteceTestCase
{
    private static final String NEW_PASSWORD = "password";
    private static final String PASSWORD = "Pa55word!";
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String FORGED_HOST = "forged-host.example.test";
    private LuteceDefaultAdminUser user;
    private @Inject IPasswordFactory passwordFactory;
    private @Inject IAdminUserDAO adminUserDAO;
    private @Inject AdminLoginJspBean bean;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    public void setUp( ) throws Exception
    {
        assertFalse( PASSWORD.equals( NEW_PASSWORD ) );

        String randomUsername = "user" + new SecureRandom( ).nextLong( );

        user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( PASSWORD ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
    }

    @AfterEach
    public void tearDown( ) throws Exception
    {
        AdminUserTestUtils.removeUser( user );
    }
    @Test
    public void testDoLogin( ) throws Exception
    {
        // a user whose password has expired is asked to change it
        LuteceDefaultAdminUser expiredPasswordUser = AdminUserTestUtils.createUser( passwordFactory, 0 );
        try
        {
            expiredPasswordUser.setPasswordMaxValidDate( new Timestamp( System.currentTimeMillis( ) - 60000L ) );
            AdminUserHome.update( expiredPasswordUser );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
            bean.doLogin( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MESSAGE_AUTH_FAILURE, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( Parameters.ACCESS_CODE, expiredPasswordUser.getAccessCode( ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
            bean.doLogin( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MESSAGE_AUTH_FAILURE, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
            request.addParameter( Parameters.ACCESS_CODE, expiredPasswordUser.getAccessCode( ) );
            request.addParameter( Parameters.PASSWORD, AdminUserTestUtils.PASSWORD );
            bean.doLogin( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MESSAGE_USER_MUST_CHANGE_PASSWORD, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( expiredPasswordUser );
            // the login without access code is logged as a failure of an empty access code
            AdminUserTestUtils.removeConnectionLogs( "" );
        }
    }
    @Test
    public void testDoLoginRefusedDuringTheLockIsNotCountedAsAFailure( ) throws Exception
    {
        String strMaxFailed = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        String strInterval = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        try
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, "3" );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, "10" );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            UserLog userLog = new UserLog( );
            userLog.setAccessCode( user.getAccessCode( ) );
            for ( int i = 0; i < 3; i++ )
            {
                UserLog failure = new UserLog( );
                failure.setAccessCode( user.getAccessCode( ) );
                // the failures of the access code from the address of the request lock this pair
                failure.setIpAddress( fr.paris.lutece.util.http.SecurityUtil.getRealIp( request ) );
                failure.setDateLogin( new java.sql.Timestamp( System.currentTimeMillis( ) - 60000L ) );
                failure.setLoginStatus( UserLog.LOGIN_DENIED );
                UserLogHome.addUserLog( failure );
            }
            assertEquals( 3, UserLogHome.getLoginErrorsByAccessCode( userLog, 10 ) );

            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
            request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
            request.addParameter( Parameters.PASSWORD, PASSWORD );
            bean.doLogin( request );

            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message, "the locked access code is refused" );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertEquals( 3, UserLogHome.getLoginErrorsByAccessCode( userLog, 10 ), "the refusal of the lock is not logged as a failure" );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, strMaxFailed );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, strInterval );
        }
    }
    /**
     * A failed login gives one line with the address of the client, and nothing of what was typed
     */
    @Test
    public void testFailedLoginIsInTheSecurityLog( ) throws Exception
    {
        String strTyped = "typed" + System.nanoTime( );

        try ( LogCapture log = new LogCapture( "lutece.security" ) )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
            request.addParameter( Parameters.ACCESS_CODE, strTyped );
            request.addParameter( Parameters.PASSWORD, strTyped );
            bean.doLogin( request );

            List<String> listLines = log.messages( Level.WARN );
            assertEquals( 1, listLines.size( ), listLines.toString( ) );
            assertEquals( "Request refused: event=login.failed reason=invalid_credentials account=- ip=" + fr.paris.lutece.util.http.SecurityUtil.getRealIp( request )
                    + " target=AdminLogin", listLines.get( 0 ) );
        }
        finally
        {
            AdminUserTestUtils.removeConnectionLogs( strTyped );
        }
    }

    @Test
    public void testDoLoginNoCSRFToken( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
        request.addParameter( Parameters.PASSWORD, PASSWORD );
        try
        {
            bean.doLogin( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
    }
    @Test
    public void testDoLoginBadCSRFToken( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) + "b" );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
        request.addParameter( Parameters.PASSWORD, PASSWORD );
        try
        {
            bean.doLogin( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
    }
    @Test
    public void testDoLoginDisabledLuteceUser( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
        assertDisabledUserLoginFails( request, 1 );
    }
    @Test
    public void testDoLoginDisabledRedacUser( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
        assertDisabledUserLoginFails( request, 2 );
    }
    @Test
    public void testDoLoginDisabledValidUser( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_login.html" ) );
        assertDisabledUserLoginFails( request, 3 );
    }
    /**
     * The login of a disabled user of the given level, created for the test, fails
     */
    private void assertDisabledUserLoginFails( MockHttpServletRequest request, int nLevel ) throws Exception
    {
        LuteceDefaultAdminUser disabledUser = AdminUserTestUtils.createUser( passwordFactory, nLevel );
        try
        {
            disabledUser.setStatus( AdminUser.NOT_ACTIVE_CODE );
            AdminUserHome.update( disabledUser );
            request.addParameter( Parameters.ACCESS_CODE, disabledUser.getAccessCode( ) );
            request.addParameter( Parameters.PASSWORD, AdminUserTestUtils.PASSWORD );
            bean.doLogin( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MESSAGE_AUTH_FAILURE, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( disabledUser );
        }
    }

    @Test
    public void testDoForgotPasswordNoParam( ) throws Exception
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        bean.doForgotPassword( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
    }
    @Test
    public void testDoForgotPasswordDoesNotExist( ) throws Exception
    {


        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.ACCESS_CODE, "DOES_NOT_EXIST" );
        String url = bean.doForgotPassword( request );
        assertTrue( url != null && url.endsWith ( "AdminMessage.jsp" ) );
    }
    @Test
    public void testDoForgotPasswordNoEmail( ) throws Exception
    {
        user.setEmail( null );
        adminUserDAO.store( user );



        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
        String url = bean.doForgotPassword( request );
        assertTrue( url != null && url.endsWith ( "AdminMessage.jsp" ) );
    }
    @Test
    public void testDoForgotPassword( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "lutece.example.test" );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
        System.setProperty( PROPERTY_ALLOWED_HOSTS, "other.example.test, LUTECE.example.test" );
        try
        {
            bean.doForgotPassword( request );
        }
        finally
        {
            System.clearProperty( PROPERTY_ALLOWED_HOSTS );
        }
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_forgot_password.notFound", Locale.FRENCH ),
                message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoSessionLock( )
    {
        boolean previousSessionLockParam = setSessionLock( false );

        try
        {
            doResetPasswordTest( );
        }
        finally
        {
            restoreSessionLock( previousSessionLockParam );
        }
    }
    @Test
    public void testDoResetPasswordSessionLock( )
    {
        boolean previousSessionLockParam = setSessionLock( true );

        try
        {
            doResetPasswordTest( );
        }
        finally
        {
            restoreSessionLock( previousSessionLockParam );
        }
    }

    @Test
    public void testDoResetPasswordClearsThePasswordResetFlag( )
    {
        LuteceDefaultAdminUser storedUser = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );
        storedUser.setPasswordReset( true );
        AdminUserHome.update( storedUser );
        assertTrue( AdminUserHome.findByPrimaryKey( user.getUserId( ) ).isPasswordReset( ) );

        doResetPasswordTest( );

        assertFalse( AdminUserHome.findByPrimaryKey( user.getUserId( ) ).isPasswordReset( ), "the password chosen by the user is not to be changed" );
    }

    private void doResetPasswordTest( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_INFO, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertFalse( storedUser.getPassword( ).check( PASSWORD ) );
        assertTrue( storedUser.getPassword( ).check( NEW_PASSWORD ) );
        List<IPassword> passwordHistory = AdminUserHome.selectUserPasswordHistory( user.getUserId( ) );
        boolean found = false;
        for ( IPassword password : passwordHistory )
        {
            if ( password.check( NEW_PASSWORD ) )
            {
                found = true;
                break;
            }
        }
        assertTrue( found );
    }

    @Test
    public void testDoResetPasswordSessionLockDifferentSessions( )
    {
        boolean previousSessionLockParam = setSessionLock( true );

        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setMethod( "POST" );
            request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
            Date timestamp = new Date( );
            String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
            request.changeSessionId( );
            request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
            request.setParameter( "token", token );
            request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
            request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

            String res = bean.doResetPassword( request );
            assertNotNull( res );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertNotNull( storedUser );
            assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
        }
        finally
        {
            restoreSessionLock( previousSessionLockParam );
        }
    }

    private boolean setSessionLock( boolean locked )
    {
        boolean previous = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, Boolean.valueOf( locked ).toString( ) );
        return previous;
    }

    private void restoreSessionLock( boolean previousSessionLockParam )
    {
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, Boolean.valueOf( previousSessionLockParam ).toString( ) );
    }
    @Test
    public void testDoResetPasswordShortPassword( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        String newPassword = "p";
        request.setParameter( Parameters.NEW_PASSWORD, newPassword );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, newPassword );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordChangedPassword( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        final String changedPassword = PASSWORD + "_changed";
        assertFalse( PASSWORD.equals( changedPassword ) );
        assertFalse( NEW_PASSWORD.equals( changedPassword ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( changedPassword ) );
        adminUserDAO.store( user, PasswordUpdateMode.UPDATE );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( changedPassword ) );
    }
    @Test
    public void testDoResetPasswordExpiredToken( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date(
                new Date( ).getTime( ) + 1 + ( 1000L * 60 * AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) ) );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNonexistentUser( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( Integer.MAX_VALUE ) );
        Date timestamp = new Date( );
        String token = AdminUserHome.getUserPasswordResetToken( Integer.MAX_VALUE, timestamp,
                AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) ? request.getSession( ).getId( ) : null );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }
    @Test
    public void testDoResetPasswordBadToken( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        char [ ] tokenCharacters = token.toCharArray( );
        tokenCharacters [0] += 1;
        request.setParameter( "token", new String( tokenCharacters ) );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordDifferentPasswords( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD + "diff" );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoNewPassword( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoConfirmPassword( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordGET( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "GET" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        try
        {
            bean.doResetPassword( request );
            fail( "should have thrown" );
        }
        catch( AppException e )
        {
        }
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoTimestamp( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoUserId( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        Date timestamp = new Date( );
        String token = AdminUserService.getUserPasswordResetToken( user, timestamp, request );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( "token", token );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testDoResetPasswordNoToken( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( Parameters.USER_ID, Integer.toString( user.getUserId( ) ) );
        Date timestamp = new Date( );
        request.setParameter( "ts", Long.toString( timestamp.getTime( ) ) );
        request.setParameter( Parameters.NEW_PASSWORD, NEW_PASSWORD );
        request.setParameter( Parameters.CONFIRM_NEW_PASSWORD, NEW_PASSWORD );

        String res = bean.doResetPassword( request );
        assertNotNull( res );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        LuteceDefaultAdminUser storedUser = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
        assertNotNull( storedUser );
        assertTrue( storedUser.getPassword( ).check( PASSWORD ) );
    }
    @Test
    public void testGetResetPasswordNoRequestParameters( )
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.getResetPassword( request );
        assertTrue( "The template failed", true );
    }

    /**
     * The error message of the forgotten password form leads back to that form when there is no page to go back to
     */
    @Test
    public void testDoForgotPasswordMissingAccessCodeReturnsToTheForm( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.doForgotPassword( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/AdminForgotPassword.jsp" ), message.getBackUrl( ) );
    }

    /**
     * Without lutece.base.url and with a host the configuration does not list, the password reset mail is not sent: its link would carry
     * the host of the request
     */
    @Test
    public void testDoForgotPasswordUnknownHostSendsNoMail( )
    {
        assertNull( AppPropertiesService.getProperty( PROPERTY_BASE_URL ), "test written for a site without lutece.base.url" );
        drainMailQueue( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", FORGED_HOST );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );

        bean.doForgotPassword( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_forgot_password.unavailable", Locale.FRENCH ),
                message.getText( Locale.FRENCH ) );
        assertTrue( AlternativeMockMailQueue.getSentMails( ).isEmpty( ), "no mail sent" );
    }

    /**
     * With lutece.base.url, the link of the password reset mail is built from it, whatever the host of the request
     */
    @Test
    public void testDoForgotPasswordLinkFromBaseUrl( )
    {
        drainMailQueue( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", FORGED_HOST );
        request.addParameter( Parameters.ACCESS_CODE, user.getAccessCode( ) );
        System.setProperty( PROPERTY_BASE_URL, "https://lutece.example.test/site" );
        try
        {
            bean.doForgotPassword( request );
        }
        finally
        {
            System.clearProperty( PROPERTY_BASE_URL );
        }

        List<MailItem> mails = AlternativeMockMailQueue.getSentMails( );
        assertEquals( 1, mails.size( ), "reset mail sent" );
        MailItem mail = mails.get( 0 );
        assertTrue( mail.getMessage( ).contains( "https://lutece.example.test/site/jsp/admin/AdminResetPassword.jsp" ), mail.getMessage( ) );
        assertFalse( mail.getMessage( ).contains( FORGED_HOST ), mail.getMessage( ) );
    }

    /**
     * The forgotten access code mail is not sent either when the host of the request is not trusted
     */
    @Test
    public void testDoForgotLoginUnknownHostSendsNoMail( )
    {
        assertNull( AppPropertiesService.getProperty( PROPERTY_BASE_URL ), "test written for a site without lutece.base.url" );
        drainMailQueue( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", FORGED_HOST );
        request.addParameter( Parameters.EMAIL, user.getEmail( ) );

        bean.doForgotLogin( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_forgot_login.unavailable", Locale.FRENCH ),
                message.getText( Locale.FRENCH ) );
        assertTrue( AlternativeMockMailQueue.getSentMails( ).isEmpty( ), "no mail sent" );
    }

    private static void drainMailQueue( )
    {
        AlternativeMockMailQueue.clearSentMails( );
    }

    /**
     * The site properties written in the login page are escaped for their context: a JavaScript string, and the SVG logo sanitized
     */
    @Test
    public void testGetLoginEscapesTheSiteProperties( ) throws Exception
    {
        String [ ] keys = {
                "portal.site.site_property.layout.login.image", "portal.site.site_property.back_images", "portal.site.site_property.logo_svg.textblock",
                "portal.site.site_property.logo_url"
        };
        java.util.Map<String, String> previous = new java.util.HashMap<>( );
        for ( String strKey : keys )
        {
            previous.put( strKey, fr.paris.lutece.portal.service.datastore.DatastoreService.getDataValue( strKey, "" ) );
        }
        try
        {
            fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( keys [0], "a.png';window.bhsecImage=1;//" );
            fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( keys [1], "b.png';window.bhsecBack=1;//" );
            fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( keys [2],
                    "<svg viewBox=\"0 0 10 10\" width=\"60\"><path d=\"M0 0h10v10z\" fill=\"#3c67ff\" onclick=\"window.bhsecClick=1\"/>"
                            + "<script>window.bhsecSvg=1</script><foreignObject><iframe src=\"javascript:1\"></iframe></foreignObject></svg>" );
            fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( keys [3], "" );

            String strHtml = bean.getLogin( new MockHttpServletRequest( ), new fr.paris.lutece.test.mocks.MockHttpServletResponse( ) );

            assertFalse( strHtml.contains( "a.png';window" ), "login image left the JavaScript string" );
            assertTrue( strHtml.contains( "a.png\\';window.bhsecImage" ), "login image escaped as a JavaScript string" );
            assertFalse( strHtml.contains( "b.png';window" ), "background image left the JavaScript string" );
            assertFalse( strHtml.contains( "bhsecSvg" ), "script of the SVG logo removed" );
            assertFalse( strHtml.contains( "bhsecClick" ), "event attribute of the SVG logo removed" );
            assertFalse( strHtml.contains( "<iframe" ), "foreign content of the SVG logo removed" );
            assertTrue( strHtml.contains( "M0 0h10v10z" ) && strHtml.contains( "#3c67ff" ), "drawing of the SVG logo kept" );
        }
        finally
        {
            for ( String strKey : keys )
            {
                fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( strKey, previous.get( strKey ) );
            }
        }
    }

    private MockHttpServletRequest formContactRequest( String strIp, String strMessage, boolean bToken )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setRemoteAddr( strIp );
        request.addParameter( "message_contact", strMessage );
        if ( bToken )
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/admin_form_contact.html" ) );
        }
        return request;
    }

    private static String randomIp( )
    {
        SecureRandom random = new SecureRandom( );
        return "10." + random.nextInt( 256 ) + "." + random.nextInt( 256 ) + "." + random.nextInt( 256 );
    }

    /**
     * The anonymous contact form is refused without its security token: no mail
     */
    @Test
    public void testDoFormContactWithoutTokenIsRefused( )
    {
        drainMailQueue( );
        MockHttpServletRequest request = formContactRequest( randomIp( ), "hello", false );

        assertThrows( AccessDeniedException.class, ( ) -> bean.doFormContact( request ) );
        assertTrue( AlternativeMockMailQueue.getSentMails( ).isEmpty( ), "no mail sent" );
    }

    /**
     * The message is sent as text in the mail template (escaped), one mail per administrator, each with one recipient
     */
    @Test
    public void testDoFormContactOneEscapedMailPerAdministrator( ) throws AccessDeniedException
    {
        user.setUserLevel( 0 );
        adminUserDAO.store( user );
        drainMailQueue( );

        bean.doFormContact( formContactRequest( randomIp( ), "<b>bold</b> <a href=\"https://example.test/x\">link</a>", true ) );

        List<MailItem> mails = AlternativeMockMailQueue.getSentMails( );
        assertFalse( mails.isEmpty( ), "mails sent" );
        assertTrue( mails.stream( ).anyMatch( m -> user.getEmail( ).equals( m.getRecipientsTo( ) ) ), "a mail to the administrator of level 0" );
        for ( MailItem mail : mails )
        {
            assertFalse( mail.getRecipientsTo( ).contains( ";" ), "one recipient per mail: " + mail.getRecipientsTo( ) );
            assertFalse( mail.getMessage( ).contains( "<b>bold</b>" ) || mail.getMessage( ).contains( "<a href=\"https://example.test" ),
                    "message escaped: " + mail.getMessage( ) );
            assertTrue( mail.getMessage( ).contains( "&lt;b&gt;bold&lt;/b&gt;" ), "message kept as text: " + mail.getMessage( ) );
        }
    }

    /**
     * The contact form sends at most the configured number of messages per address within the interval (default 3 per 60 minutes)
     */
    @Test
    public void testDoFormContactLimitedPerAddress( ) throws AccessDeniedException
    {
        String strIp = randomIp( );
        for ( int i = 0; i < 3; i++ )
        {
            MockHttpServletRequest request = formContactRequest( strIp, "message " + i, true );
            bean.doFormContact( request );
            assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_form_contact.sendingSuccess", Locale.FRENCH ),
                    AdminMessageService.getMessage( request ).getText( Locale.FRENCH ), "message " + i );
        }
        drainMailQueue( );
        MockHttpServletRequest request = formContactRequest( strIp, "message 4", true );

        bean.doFormContact( request );

        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_form_contact.tooManyMessages", Locale.FRENCH ),
                AdminMessageService.getMessage( request ).getText( Locale.FRENCH ) );
        assertTrue( AlternativeMockMailQueue.getSentMails( ).isEmpty( ), "no mail sent" );
        // another address is not limited
        MockHttpServletRequest other = formContactRequest( randomIp( ), "message", true );
        bean.doFormContact( other );
        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_form_contact.sendingSuccess", Locale.FRENCH ),
                AdminMessageService.getMessage( other ).getText( Locale.FRENCH ) );
    }

    private MockHttpServletRequest forgottenRequest( String strIp, String strParameter, String strValue )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setRemoteAddr( strIp );
        request.addHeader( "Host", "lutece.example.test" );
        request.addParameter( strParameter, strValue );
        return request;
    }

    private interface Forgotten
    {
        String call( MockHttpServletRequest request ) throws Exception;
    }

    private String [ ] answer( Forgotten forgotten, MockHttpServletRequest request ) throws Exception
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, "lutece.example.test" );
        try
        {
            String strUrl = forgotten.call( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            return new String [ ] {
                    strUrl, message == null ? null : message.getText( Locale.FRENCH ), message == null ? null : message.getUrl( )
            };
        }
        finally
        {
            System.clearProperty( PROPERTY_ALLOWED_HOSTS );
        }
    }

    /**
     * "Forgotten password" answers the same for an unknown access code, an account without e-mail and an account with an e-mail
     */
    @Test
    public void testDoForgotPasswordSameAnswerWhetherTheAccountExists( ) throws Exception
    {
        String strIp = randomIp( );
        String [ ] known = answer( bean::doForgotPassword, forgottenRequest( strIp, Parameters.ACCESS_CODE, user.getAccessCode( ) ) );
        String [ ] unknown = answer( bean::doForgotPassword, forgottenRequest( strIp, Parameters.ACCESS_CODE, "DOES_NOT_EXIST" ) );
        assertArrayEquals( known, unknown, "unknown access code" );
        user.setEmail( null );
        adminUserDAO.store( user );
        assertArrayEquals( known, answer( bean::doForgotPassword, forgottenRequest( strIp, Parameters.ACCESS_CODE, user.getAccessCode( ) ) ),
                "account without e-mail" );
    }

    /**
     * "Forgotten access code" answers the same for an unknown e-mail address and the address of an account
     */
    @Test
    public void testDoForgotLoginSameAnswerWhetherTheAddressExists( ) throws Exception
    {
        String strIp = randomIp( );
        String [ ] known = answer( bean::doForgotLogin, forgottenRequest( strIp, Parameters.EMAIL, user.getEmail( ) ) );
        String [ ] unknown = answer( bean::doForgotLogin, forgottenRequest( strIp, Parameters.EMAIL, "nobody" + new SecureRandom( ).nextLong( ) + "@lutece.fr" ) );
        assertArrayEquals( known, unknown );
    }

    /**
     * The forgotten password and access code requests are limited per client address (default 5 within 60 minutes, both forms together)
     */
    @Test
    public void testForgottenRequestsLimitedPerAddress( ) throws Exception
    {
        String strIp = randomIp( );
        for ( int i = 0; i < 5; i++ )
        {
            answer( ( i % 2 == 0 ) ? bean::doForgotPassword : bean::doForgotLogin,
                    forgottenRequest( strIp, ( i % 2 == 0 ) ? Parameters.ACCESS_CODE : Parameters.EMAIL, ( i % 2 == 0 ) ? "DOES_NOT_EXIST" : "x@lutece.fr" ) );
        }
        drainMailQueue( );
        String [ ] limited = answer( bean::doForgotPassword, forgottenRequest( strIp, Parameters.ACCESS_CODE, user.getAccessCode( ) ) );
        assertEquals( I18nService.getLocalizedString( "portal.admin.message.admin_forgot_password.tooManyRequests", Locale.FRENCH ), limited [1] );
        assertTrue( AlternativeMockMailQueue.getSentMails( ).isEmpty( ), "no mail sent" );
        String [ ] other = answer( bean::doForgotPassword, forgottenRequest( randomIp( ), Parameters.ACCESS_CODE, user.getAccessCode( ) ) );
        assertFalse( limited [1].equals( other [1] ), "another address is not limited" );
        assertEquals( 1, AlternativeMockMailQueue.getSentMails( ).size( ) );
    }
}
