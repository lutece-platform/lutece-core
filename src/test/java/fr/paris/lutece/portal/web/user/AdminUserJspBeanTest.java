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

import org.apache.logging.log4j.Level;
import fr.paris.lutece.portal.service.init.LogCapture;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.rbac.RBACRoleHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.role.Role;
import fr.paris.lutece.portal.business.role.RoleHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.business.user.parameter.DefaultUserParameterHome;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroup;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.datastore.DatastoreTestUtils;
import fr.paris.lutece.portal.service.admin.PasswordResetException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import freemarker.core.HTMLOutputFormat;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.regularexpression.RegularExpressionService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.service.template.DatabaseTemplateService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.BeanUtils;
import fr.paris.lutece.portal.service.util.RemovalListener;
import fr.paris.lutece.portal.service.util.RemovalListenerService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.dashboard.AdminDashboardJspBean;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.ReflectionTestUtils;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockMultipartItem;
import fr.paris.lutece.test.mocks.TemporaryMultipartItemFactory;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

public class AdminUserJspBeanTest extends LuteceTestCase
{
    public static final String RIGHT_CORE_USERS_MANAGEMENT = "CORE_USERS_MANAGEMENT";
    private @Inject IPasswordFactory passwordFactory;
    private @Inject AdminUserJspBean bean;
    private @Inject ISecurityTokenService _securityTokenService;
    private static final String PREFIX_SECURITY_PARAMETERS = "core.advanced_parameters.";
    private LuteceDefaultAdminUser _administrator;
    private Map<String, String> _mapSecurityParameters;

    @BeforeEach
    public void setUp( )
    {
        // the security parameters the tests change are put back as they were
        _mapSecurityParameters = DatastoreTestUtils.save( PREFIX_SECURITY_PARAMETERS );
        // an administrator of the test: the "admin" account of the initial data is left as the other tests expect it
        _administrator = AdminUserTestUtils.createAdministrator( passwordFactory );
    }

    @AfterEach
    public void tearDown( )
    {
        AdminUserTestUtils.removeUser( _administrator );
        DatastoreTestUtils.restore( PREFIX_SECURITY_PARAMETERS, _mapSecurityParameters );
    }

    @Test
    public void testDoCreateAdminUser( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
        bean.doCreateAdminUser( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

        String randomUserName = "User_" + new SecureRandom( ).nextLong( );
        try
        {
            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", "   " );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", _administrator.getAccessCode( ) );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.user.accessCodeAlreadyUsed", Locale.FRENCH ),
                    message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", _administrator.getEmail( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.user.accessEmailUsed", Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.USER_ACCESS_DENIED, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.addParameter( "first_password", randomUserName );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.differentsPassword", Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.addParameter( "first_password", randomUserName );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.differentsPassword", Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.addParameter( "first_password", randomUserName );
            request.addParameter( "second_password", randomUserName );
            request.addParameter( "status", Integer.toString( AdminUser.ACTIVE_CODE ) ); // NPE if absent
            request.addParameter( "language", "fr" ); // NPE if absent
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNull( message );
            AdminUser createdUser = AdminUserHome.findUserByLogin( randomUserName );
            assertNotNull( createdUser );
            LuteceDefaultAdminUser createdUserWithPassword = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( createdUser.getUserId( ) );
            assertNotNull( createdUserWithPassword );
            assertTrue( createdUserWithPassword.getPassword( ).check( randomUserName ) );
        }
        finally
        {
            AdminUser user = AdminUserHome.findUserByLogin( randomUserName );
            if ( user != null )
            {
                AdminUserTestUtils.removeUser( user );
            }
        }
    }
    @Test
    public void testDoCreateAdminUserInvalidToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String randomUserName = "User_" + new SecureRandom( ).nextLong( );
        try
        {
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.addParameter( "first_password", randomUserName );
            request.addParameter( "second_password", randomUserName );
            request.addParameter( "status", Integer.toString( AdminUser.ACTIVE_CODE ) ); // NPE if absent
            request.addParameter( "language", "fr" ); // NPE if absent
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) + "b" );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNull( message );
            AdminUser createdUser = AdminUserHome.findUserByLogin( randomUserName );
            assertNull( createdUser );
        }
        finally
        {
            AdminUser user = AdminUserHome.findUserByLogin( randomUserName );
            if ( user != null )
            {
                AdminUserTestUtils.removeUser( user );
            }
        }
    }
    @Test
    public void testDoCreateAdminUserNoToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String randomUserName = "User_" + new SecureRandom( ).nextLong( );
        try
        {
            request.addParameter( "access_code", randomUserName );
            request.addParameter( "last_name", randomUserName );
            request.addParameter( "first_name", randomUserName );
            request.addParameter( "email", randomUserName + "@lutece.fr" );
            request.addParameter( "user_level", "0" );
            request.addParameter( "first_password", randomUserName );
            request.addParameter( "second_password", randomUserName );
            request.addParameter( "status", Integer.toString( AdminUser.ACTIVE_CODE ) ); // NPE if absent
            request.addParameter( "language", "fr" ); // NPE if absent
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doCreateAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNull( message );
            AdminUser createdUser = AdminUserHome.findUserByLogin( randomUserName );
            assertNull( createdUser );
        }
        finally
        {
            AdminUser user = AdminUserHome.findUserByLogin( randomUserName );
            if ( user != null )
            {
                AdminUserTestUtils.removeUser( user );
            }
        }
    }

    private AdminUser getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( )
    {
        AdminUser user = new AdminUser( );
        user.setUserLevel( 1 );
        Map<String, Right> rights = new HashMap<>( 1 );
        rights.put( RIGHT_CORE_USERS_MANAGEMENT, new Right( ) );
        user.setRights( rights );
        return user;
    }

    private AdminUser getLevel0AdminUserWithCORE_USERS_MANAGEMENTRight( )
    {
        AdminUser user = new AdminUser( );
        user.setUserLevel( 0 );
        Map<String, Right> rights = new HashMap<>( 1 );
        rights.put( RIGHT_CORE_USERS_MANAGEMENT, new Right( ) );
        user.setRights( rights );
        return user;
    }
    @Test
    public void testDoModifyAdminUser( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser userToModify = getUserToModify( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            try
            {
                bean.doModifyAdminUser( request );
                fail( "Should not be able to modify a user with a lower level" );
            }
            catch( AccessDeniedException e )
            {
            }

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            final String modifiedName = userToModify.getAccessCode( ) + "_mod";

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", modifiedName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", "  " );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", _administrator.getAccessCode( ) );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", modifiedName + "@lutece.fr" );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.user.accessCodeAlreadyUsed", Locale.FRENCH ),
                    message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", _administrator.getEmail( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.user.accessEmailUsed", Locale.FRENCH ), message.getText( Locale.FRENCH ) );
        }
        finally
        {
            disposeOfUser( userToModify );
        }
    }
    @Test
    public void testDoModifyAdminUserSuccess( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser userToModify = getUserToModify( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            final String modifiedName = userToModify.getAccessCode( ) + "_mod";
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", userToModify.getEmail( ) );
            request.addParameter( "status", Integer.toString( AdminUser.NOT_ACTIVE_CODE ) );
            request.addParameter( "language", Locale.KOREA.toString( ) );
            request.addParameter("user_level", "0");
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );
            bean.doModifyAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNull( message );
            AdminUser stored = AdminUserHome.findByPrimaryKey( userToModify.getUserId( ) );
            assertNotNull( stored );
            assertEquals( modifiedName, stored.getAccessCode( ) );
            assertEquals( modifiedName, stored.getFirstName( ) );
            assertEquals( modifiedName, stored.getLastName( ) );
            assertEquals( AdminUser.NOT_ACTIVE_CODE, stored.getStatus( ) );
            assertEquals( Locale.KOREA.toString( ).toLowerCase( ), stored.getLocale( ).toString( ).toLowerCase( ) );
        }
        finally
        {
            disposeOfUser( userToModify );
        }
    }
    @Test
    public void testDoModifyAdminUserNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser userToModify = getUserToModify( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            final String modifiedName = userToModify.getAccessCode( ) + "_mod";
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", userToModify.getEmail( ) );
            request.addParameter( "status", Integer.toString( AdminUser.NOT_ACTIVE_CODE ) );
            request.addParameter( "language", Locale.KOREA.toString( ) );
            bean.doModifyAdminUser( request );
            fail( "Should have thrown " );
        }
        catch( AccessDeniedException e )
        {
            AdminUser stored = AdminUserHome.findByPrimaryKey( userToModify.getUserId( ) );
            assertNotNull( stored );
            assertEquals( userToModify.getAccessCode( ), stored.getAccessCode( ) );
            assertEquals( userToModify.getFirstName( ), stored.getFirstName( ) );
            assertEquals( userToModify.getLastName( ), stored.getLastName( ) );
            assertEquals( AdminUser.ACTIVE_CODE, stored.getStatus( ) );
            assertEquals( LocaleService.getDefault( ), stored.getLocale( ) );
        }
        finally
        {
            disposeOfUser( userToModify );
        }
    }
    @Test
    public void testDoModifyAdminUserInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser userToModify = getUserToModify( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            final String modifiedName = userToModify.getAccessCode( ) + "_mod";
            request.addParameter( "access_code", modifiedName );
            request.addParameter( "last_name", modifiedName );
            request.addParameter( "first_name", modifiedName );
            request.addParameter( "email", userToModify.getEmail( ) );
            request.addParameter( "status", Integer.toString( AdminUser.NOT_ACTIVE_CODE ) );
            request.addParameter( "language", Locale.KOREA.toString( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) + "b" );
            bean.doModifyAdminUser( request );
            fail( "Should have thrown " );
        }
        catch( AccessDeniedException e )
        {
            AdminUser stored = AdminUserHome.findByPrimaryKey( userToModify.getUserId( ) );
            assertNotNull( stored );
            assertEquals( userToModify.getAccessCode( ), stored.getAccessCode( ) );
            assertEquals( userToModify.getFirstName( ), stored.getFirstName( ) );
            assertEquals( userToModify.getLastName( ), stored.getLastName( ) );
            assertEquals( AdminUser.ACTIVE_CODE, stored.getStatus( ) );
            assertEquals( LocaleService.getDefault( ), stored.getLocale( ) );
        }
        finally
        {
            disposeOfUser( userToModify );
        }
    }

    /**
     * @return an administrator of level 1 without any right, in the session only
     */
    private AdminUser getLevel1AdminUserWithoutRight( )
    {
        AdminUser user = new AdminUser( );
        user.setUserLevel( 1 );
        return user;
    }

    private AdminUser getUserToModify( )
    {
        String randomName = "User_" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( );
        user.setAccessCode( randomName );
        user.setFirstName( randomName );
        user.setLastName( randomName );
        user.setEmail( randomName + "@lutece.fr" );
        user.setUserLevel( 0 );
        user.setStatus( AdminUser.ACTIVE_CODE );
        user.setPassword( passwordFactory.getPasswordFromCleartext( "PASSWORD" ) );
        AdminUserHome.create( user );
        AdminUserHome.createRightForUser( user.getUserId( ), RIGHT_CORE_USERS_MANAGEMENT );
        AdminUserHome.createRoleForUser( user.getUserId( ), "all_site_manager" );
        return AdminUserHome.findByPrimaryKey( user.getUserId( ) );
    }

    private void disposeOfUser( AdminUser user )
    {
        AdminUserTestUtils.removeUser( user );
    }
    @Test
    public void testDoUseAdvancedSecurityParametersDoNotChangePassword( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean bUseAdvancesSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        try
        {
            LuteceDefaultAdminUser admin = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( _administrator.getUserId( ) );
            assertTrue( admin.getPassword( ).check( AdminUserTestUtils.PASSWORD ) );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            registerAdminUserAdmin( request );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );

            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            bean.doUseAdvancedSecurityParameters( request );
            admin = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( _administrator.getUserId( ) );
            assertTrue( admin.getPassword( ).check( AdminUserTestUtils.PASSWORD ) );
        }
        finally
        {
            if ( bUseAdvancesSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testGetCreateAdminUserTEMPLATE_DEFAULT_CREATE_USER( ) throws PasswordResetException, AccessDeniedException
    {
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.getCreateAdminUser( request );
        }
        catch( AppException e )
        {
            fail( "Shouldn't have thrown" );
        }
    }
    @Test
    public void testGetModifyUserPasswordUserNotfound( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "id_user", Integer.toString( Integer.MIN_VALUE ) );
        try
        {
            bean.getModifyUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AppException e )
        {
            // OK
        }
    }
    @Test
    public void testGetModifyUserPasswordNotDefaultModule( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "id_user", Integer.toString( _administrator.getUserId( ) ) );
        ReflectionTestUtils.setField( AdminAuthenticationService.getInstance( ), "_bUseDefaultModule", Boolean.FALSE );
        try
        {
            bean.getModifyUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AppException e )
        {
            // OK
        }
        finally
        {
            ReflectionTestUtils.setField( AdminAuthenticationService.getInstance( ), "_bUseDefaultModule", Boolean.TRUE );
        }
    }
    @Test
    public void testGetModifyUserPasswordNoRight( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithoutRight( ) );
        request.setParameter( "id_user", Integer.toString( _administrator.getUserId( ) ) );
        try
        {
            bean.getModifyUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
    }
    @Test
    public void testGetModifyUserPassword( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( _administrator.getUserId( ) ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            String html = bean.getModifyUserPassword( request );
            assertNotNull( html );
            assertTrue( html.contains( HTMLOutputFormat.INSTANCE.escapePlainText( I18nService.getLocalizedString( "portal.users.modify_user_password.pageTitle", Locale.FRANCE ) ) ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithoutRight( ) );
        request.setParameter( "id_user", Integer.toString( _administrator.getUserId( ) ) );
        try
        {
            bean.doModifyAdminUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
    }
    @Test
    public void testDoModifyAdminUserPassword( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            String password = "CHANGEDCHANGED";
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            String url = bean.doModifyAdminUserPassword( request );
            assertEquals( "ManageUsers.jsp", url );
            assertTrue( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordOfAnotherUserForcesTheChangeWhenAsked( ) throws AccessDeniedException, UserNotSignedException
    {
        String strOrigForce = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT );
        AdminUser manager = getUserToModify( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( boolean bForce : new boolean [ ] {
                    true, false
            } )
            {
                DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, Boolean.toString( bForce ) );
                MockHttpServletRequest request = new MockHttpServletRequest( );
                AdminAuthenticationService.getInstance( ).registerUser( request, manager );
                request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
                String password = bForce ? "CHANGEDCHANGED" : "CHANGEDAGAIN";
                request.setParameter( "first_password", password );
                request.setParameter( "second_password", password );
                request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
                bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
                assertEquals( "ManageUsers.jsp", bean.doModifyAdminUserPassword( request ) );
                assertEquals( bForce, AdminUserHome.findByPrimaryKey( user.getUserId( ) ).isPasswordReset( ), "force = " + bForce );
            }
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, strOrigForce );
            disposeOfUser( manager );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordNotFound( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        String password = "CHANGEDCHANGED";
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( Integer.MIN_VALUE ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            fail( "should have thrown" );
        }
        catch( AppException e )
        {
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordNoFirst( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            String password = "CHANGEDCHANGED";
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "second_password", password );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordNoSecond( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            String password = "CHANGEDCHANGED";
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordDifferentSecond( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            String password = "CHANGEDCHANGED";
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password + "-" );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordWeak( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );
            String password = "W";
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        String password = "CHANGEDCHANGED";
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserPasswordInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        String password = "CHANGEDCHANGED";
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
            request.setParameter( "first_password", password );
            request.setParameter( "second_password", password );
            request.setParameter( "token", "invalid" );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doModifyAdminUserPassword( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( password ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserRights( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( RIGHT_CORE_USERS_MANAGEMENT.equals( right.getId( ) ) )
                {
                    assertTrue( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
                else
                {
                    assertFalse( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
            }
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                request.addParameter( "right", right.getId( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRights.jsp" ) );
            bean.doModifyAdminUserRights( request );
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                assertTrue( AdminUserHome.hasRight( stored, right.getId( ) ) );
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    private AdminUser getLevel1AdminUserWithLevelManagementRight( )
    {
        AdminUser user = getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( );
        user.getRights( ).put( "CORE_LEVEL_MANAGEMENT", new Right( ) );
        return user;
    }

    private AdminUser getLevel3UserToModify( )
    {
        AdminUser user = getUserToModify( );
        user.setUserLevel( 3 );
        AdminUserHome.update( user );
        return AdminUserHome.findByPrimaryKey( user.getUserId( ) );
    }

    @Test
    public void testDoModifyAdminUserRightsAboveUserLevel( ) throws AccessDeniedException
    {
        AdminUser user = getLevel3UserToModify( );
        try
        {
            Right rightAboveLevel = RightHome.getRightsList( ).stream( ).filter( right -> right.getLevel( ) < 3 ).findFirst( ).orElseThrow( );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( "right", rightAboveLevel.getId( ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRights.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyAdminUserRights( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertFalse( AdminUserHome.hasRight( stored, rightAboveLevel.getId( ) ) );
            assertTrue( AdminUserHome.hasRight( stored, RIGHT_CORE_USERS_MANAGEMENT ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }

    @Test
    public void testDoModifyAdminUserLevelAboveOwnLevel( )
    {
        AdminUser user = getLevel3UserToModify( );
        try
        {
            for ( String strLevel : new String [ ] {
                    "0", "1"
            } )
            {
                MockHttpServletRequest request = new MockHttpServletRequest( );
                request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithLevelManagementRight( ) );
                request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
                request.addParameter( "user_level", strLevel );
                assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyAdminUser( request ) );
            }
            assertEquals( 3, AdminUserHome.findByPrimaryKey( user.getUserId( ) ).getUserLevel( ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }

    @Test
    public void testDoModifyAdminUserRightsInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( RIGHT_CORE_USERS_MANAGEMENT.equals( right.getId( ) ) )
                {
                    assertTrue( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
                else
                {
                    assertFalse( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
            }
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                request.addParameter( "right", right.getId( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRights.jsp" ) + "b" );
            bean.doModifyAdminUserRights( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( RIGHT_CORE_USERS_MANAGEMENT.equals( right.getId( ) ) )
                {
                    assertTrue( AdminUserHome.hasRight( stored, right.getId( ) ) );
                }
                else
                {
                    assertFalse( AdminUserHome.hasRight( stored, right.getId( ) ) );
                }
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserRightsNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( RIGHT_CORE_USERS_MANAGEMENT.equals( right.getId( ) ) )
                {
                    assertTrue( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
                else
                {
                    assertFalse( AdminUserHome.hasRight( user, right.getId( ) ) );
                }
            }
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                request.addParameter( "right", right.getId( ) );
            }
            bean.doModifyAdminUserRights( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( RIGHT_CORE_USERS_MANAGEMENT.equals( right.getId( ) ) )
                {
                    assertTrue( AdminUserHome.hasRight( stored, right.getId( ) ) );
                }
                else
                {
                    assertFalse( AdminUserHome.hasRight( stored, right.getId( ) ) );
                }
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserRoles( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminUserHome.removeAllRolesForUser( user.getUserId( ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            assertFalse( RBACRoleHome.findAll( ).isEmpty( ) );
            for ( RBACRole role : RBACRoleHome.findAll( ) )
            {
                request.addParameter( "roles", role.getKey( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRoles.jsp" ) );
            bean.doModifyAdminUserRoles( request );
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( RBACRole role : RBACRoleHome.findAll( ) )
            {
                assertTrue( AdminUserHome.hasRole( stored, role.getKey( ) ) );
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserRolesInvladidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( Role role : RoleHome.findAll( ) )
            {
                assertFalse( AdminUserHome.hasRole( user, role.getRole( ) ) );
            }
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            assertFalse( RoleHome.findAll( ).isEmpty( ) );
            for ( Role role : RoleHome.findAll( ) )
            {
                request.addParameter( "roles", role.getRole( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRoles.jsp" ) + "b" );
            bean.doModifyAdminUserRoles( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( Role role : RoleHome.findAll( ) )
            {
                assertFalse( AdminUserHome.hasRole( stored, role.getRole( ) ) );
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserRolesNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            for ( Role role : RoleHome.findAll( ) )
            {
                assertFalse( AdminUserHome.hasRole( user, role.getRole( ) ) );
            }
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            assertFalse( RoleHome.findAll( ).isEmpty( ) );
            for ( Role role : RoleHome.findAll( ) )
            {
                request.addParameter( "roles", role.getRole( ) );
            }
            bean.doModifyAdminUserRoles( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            for ( Role role : RoleHome.findAll( ) )
            {
                assertFalse( AdminUserHome.hasRole( stored, role.getRole( ) ) );
            }
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAdminUserWorkgroups( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminUser manager = createManagedUser( 0, null );
        AdminWorkgroup workgroup = null;
        try
        {
            workgroup = new AdminWorkgroup( );
            workgroup.setKey( user.getAccessCode( ) );
            workgroup.setDescription( user.getAccessCode( ) );
            AdminWorkgroupHome.create( workgroup );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
            // the form offers the workgroups of the current user
            AdminWorkgroupHome.addUserForWorkgroup( manager, workgroup.getKey( ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, manager );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "workgroup", workgroup.getKey( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserWorkgroups.jsp" ) );
            bean.doModifyAdminUserWorkgroups( request );
            assertNull( AdminMessageService.getMessage( request ) );
            assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
        }
        finally
        {
            if ( workgroup != null )
            {
                AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
                AdminWorkgroupHome.remove( workgroup.getKey( ) );
            }
            disposeOfUser( user );
            disposeOfUser( manager );
        }

    }
    @Test
    public void testDoModifyAdminUserWorkgroupsInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminWorkgroup workgroup = null;
        try
        {
            workgroup = new AdminWorkgroup( );
            workgroup.setKey( user.getAccessCode( ) );
            workgroup.setDescription( user.getAccessCode( ) );
            AdminWorkgroupHome.create( workgroup );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "workgroup", workgroup.getKey( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserWorkgroups.jsp" ) + "b" );
            bean.doModifyAdminUserWorkgroups( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
        }
        finally
        {
            if ( workgroup != null )
            {
                AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
                AdminWorkgroupHome.remove( workgroup.getKey( ) );
            }
            disposeOfUser( user );
        }

    }
    @Test
    public void testDoModifyAdminUserWorkgroupsNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminWorkgroup workgroup = null;
        try
        {
            workgroup = new AdminWorkgroup( );
            workgroup.setKey( user.getAccessCode( ) );
            workgroup.setDescription( user.getAccessCode( ) );
            AdminWorkgroupHome.create( workgroup );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "workgroup", workgroup.getKey( ) );
            bean.doModifyAdminUserWorkgroups( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, workgroup.getKey( ) ) );
        }
        finally
        {
            if ( workgroup != null )
            {
                AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
                AdminWorkgroupHome.remove( workgroup.getKey( ) );
            }
            disposeOfUser( user );
        }

    }
    @Test
    public void testGetAnonymizeAdminUser( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        registerAdminUserAdmin( request );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            bean.getAnonymizeAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoAnonymizeAdminUser( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );

        AdminUser the_user = AdminUserService.getAdminUser( request );

        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoAnonymizeAdminUser.jsp" ) );
            bean.doAnonymizeAdminUser( request );
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertFalse( user.getAccessCode( ).equals( stored.getAccessCode( ) ) );
            assertFalse( user.getFirstName( ).equals( stored.getFirstName( ) ) );
            assertFalse( user.getLastName( ).equals( stored.getLastName( ) ) );
            assertFalse( user.getEmail( ).equals( stored.getEmail( ) ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testGetAnonymizeAdminUserLowerLevel( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            bean.getAnonymizeAdminUser( request );
            fail( "Should not be able to anonymize a user with a lower level" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoAnonymizeAdminUserLowerLevel( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", getLevel1AdminUserWithCORE_USERS_MANAGEMENTRight( ) );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoAnonymizeAdminUser.jsp" ) );
            bean.doAnonymizeAdminUser( request );
            fail( "Should not be able to anonymize a user with a lower level" );
        }
        catch( AccessDeniedException e )
        {
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertEquals( user.getAccessCode( ), stored.getAccessCode( ) );
            assertEquals( user.getEmail( ), stored.getEmail( ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoAnonymizeAdminUserInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoAnonymizeAdminUser.jsp" ) + "b" );
            bean.doAnonymizeAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertEquals( user.getAccessCode( ), stored.getAccessCode( ) );
            assertEquals( user.getFirstName( ), stored.getFirstName( ) );
            assertEquals( user.getLastName( ), stored.getLastName( ) );
            assertEquals( user.getEmail( ), stored.getEmail( ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoAnonymizeAdminUserNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            bean.doAnonymizeAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertEquals( user.getAccessCode( ), stored.getAccessCode( ) );
            assertEquals( user.getFirstName( ), stored.getFirstName( ) );
            assertEquals( user.getLastName( ), stored.getLastName( ) );
            assertEquals( user.getEmail( ), stored.getEmail( ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoChangeFieldAnonymizeAdminUsers( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, Boolean> origStatusMap = AdminUserHome.getAnonymizationStatusUserStaticField( );
        try
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                assertTrue( entry.getValue( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            bean.doChangeFieldAnonymizeAdminUsers( request );
            for ( Entry<String, Boolean> entry : AdminUserHome.getAnonymizationStatusUserStaticField( ).entrySet( ) )
            {
                assertFalse( entry.getValue( ) );
            }
        }
        finally
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                AdminUserHome.updateAnonymizationStatusUserStaticField( entry.getKey( ), entry.getValue( ) );
            }
        }
    }
    @Test
    public void testDoChangeFieldAnonymizeAdminUsersInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, Boolean> origStatusMap = AdminUserHome.getAnonymizationStatusUserStaticField( );
        try
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                assertTrue( entry.getValue( ) );
            }
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/user/field_anonymize_admin_user.html" ) + "b" );
            bean.doChangeFieldAnonymizeAdminUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            for ( Entry<String, Boolean> entry : AdminUserHome.getAnonymizationStatusUserStaticField( ).entrySet( ) )
            {
                assertTrue( entry.getValue( ) );
            }
        }
        finally
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                AdminUserHome.updateAnonymizationStatusUserStaticField( entry.getKey( ), entry.getValue( ) );
            }
        }
    }
    @Test
    public void testDoChangeFieldAnonymizeAdminUsersNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, Boolean> origStatusMap = AdminUserHome.getAnonymizationStatusUserStaticField( );
        try
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                assertTrue( entry.getValue( ) );
            }
            bean.doChangeFieldAnonymizeAdminUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            for ( Entry<String, Boolean> entry : AdminUserHome.getAnonymizationStatusUserStaticField( ).entrySet( ) )
            {
                assertTrue( entry.getValue( ) );
            }
        }
        finally
        {
            for ( Entry<String, Boolean> entry : origStatusMap.entrySet( ) )
            {
                AdminUserHome.updateAnonymizationStatusUserStaticField( entry.getKey( ), entry.getValue( ) );
            }
        }
    }
    @Test
    public void testDoConfirmRemoveAdminUser( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doConfirmRemoveAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoRemoveAdminUser( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoRemoveUser.jsp" ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doRemoveAdminUser( request );
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertNull( stored );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoRemoveAdminUserInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoRemoveUser.jsp" ) + "b" );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doRemoveAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertNotNull( stored );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    /**
     * A plugin refusing the deletion of the user: the confirmation screen gives its reason instead of asking for the confirmation
     */
    @Test
    public void testDoConfirmRemoveAdminUserRefusedByPlugin( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        RefusingRemovalListener.refuse( user.getUserId( ) );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doConfirmRemoveAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertTrue( message.getText( Locale.ENGLISH ).contains( RefusingRemovalListener.MESSAGE ), message.getText( Locale.ENGLISH ) );
            assertTrue( message.getRequestParameters( ) == null || !message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        }
        finally
        {
            RefusingRemovalListener.clear( );
            disposeOfUser( user );
        }
    }

    /**
     * A plugin refusing the deletion of the user: a deletion posted with a valid token keeps the user
     */
    @Test
    public void testDoRemoveAdminUserRefusedByPlugin( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        RefusingRemovalListener.refuse( user.getUserId( ) );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/DoRemoveUser.jsp" ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doRemoveAdminUser( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertNotNull( AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
        }
        finally
        {
            RefusingRemovalListener.clear( );
            disposeOfUser( user );
        }
    }

    /**
     * Refuses the deletion of the users given by the test, registered once in the admin user removal service
     */
    private static final class RefusingRemovalListener implements RemovalListener
    {
        static final String MESSAGE = "resources are still assigned to this user";
        private static final java.util.Set<String> REFUSED_IDS = java.util.concurrent.ConcurrentHashMap.newKeySet( );
        private static boolean _bRegistered;

        static synchronized void refuse( int nIdUser )
        {
            if ( !_bRegistered )
            {
                CDI.current( ).select( RemovalListenerService.class, NamedLiteral.of( BeanUtils.BEAN_ADMIN_USER_REMOVAL_SERVICE ) ).get( )
                        .registerListener( new RefusingRemovalListener( ) );
                _bRegistered = true;
            }
            REFUSED_IDS.add( Integer.toString( nIdUser ) );
        }

        static void clear( )
        {
            REFUSED_IDS.clear( );
        }

        @Override
        public boolean canBeRemoved( String strId )
        {
            return !REFUSED_IDS.contains( strId );
        }

        @Override
        public String getRemovalRefusedMessage( String strId, Locale locale )
        {
            return MESSAGE;
        }
    }

    @Test
    public void testDoRemoveAdminUserNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            request.addParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doRemoveAdminUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( AdminMessageService.getMessage( request ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertNotNull( stored );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoImportUsersFromFile( ) throws AccessDeniedException, UserNotSignedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "jsp/admin/user/ImportUser.jsp" ) );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, List<MultipartItem>> multipartFiles = new HashMap<>( );
        List<MultipartItem> fileItems = new ArrayList<>( );
        MockMultipartItem file = TemporaryMultipartItemFactory.create( "import_file", "application/csv", "junit.csv" );
        OutputStreamWriter writer = new OutputStreamWriter( file.getOutputStream( ), Charset.forName( "UTF-8" ) );
        writer.write( "test;test;test;test@test.fr;" + AdminUser.ACTIVE_CODE + ";" + Locale.FRANCE + ";0;false;false;;;" );
        writer.close( );
        fileItems.add( file );
        multipartFiles.put( "import_file", fileItems );
        Map<String, String [ ]> parameters = request.getParameterMap( );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, multipartFiles, parameters );
        bean.getImportUsersFromFile( request ); // initialize _importAdminUserService
        AdminUser importedUser = null;
        try
        {
            bean.doImportUsersFromFile( multipartRequest );
            importedUser = AdminUserHome.findUserByLogin( "test" );
            assertNotNull( importedUser );
            assertEquals( "test", importedUser.getAccessCode( ) );
            assertEquals( "test", importedUser.getFirstName( ) );
            assertEquals( "test", importedUser.getLastName( ) );
            assertEquals( "test@test.fr", importedUser.getEmail( ) );
            assertEquals( AdminUser.ACTIVE_CODE, importedUser.getStatus( ) );
        }
        finally
        {
            if ( importedUser != null )
            {
                disposeOfUser( importedUser );
            }
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoImportUsersFromFileInvalidToken( ) throws AccessDeniedException, UserNotSignedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/user/ImportUser.jsp" ) + "b" );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, List<MultipartItem>> multipartFiles = new HashMap<>( );
        List<MultipartItem> fileItems = new ArrayList<>( );
        MockMultipartItem file = TemporaryMultipartItemFactory.create( "import_file", "application/csv", "junit.csv" );
        OutputStreamWriter writer = new OutputStreamWriter( file.getOutputStream( ), Charset.forName( "UTF-8" ) );
        writer.write( "test;test;test;test@test.fr;" + AdminUser.ACTIVE_CODE + ";" + Locale.FRANCE + ";0;false;false;;;" );
        writer.close( );
        fileItems.add( file );
        multipartFiles.put( "import_file", fileItems );
        Map<String, String [ ]> parameters = request.getParameterMap( );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, multipartFiles, parameters );
        bean.getImportUsersFromFile( request ); // initialize _importAdminUserService
        AdminUser importedUser = null;
        try
        {
            bean.doImportUsersFromFile( multipartRequest );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            importedUser = AdminUserHome.findUserByLogin( "test" );
            assertNull( importedUser );
        }
        finally
        {
            if ( importedUser != null )
            {
                disposeOfUser( importedUser );
            }
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoImportUsersFromFileNoToken( ) throws AccessDeniedException, UserNotSignedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        Map<String, List<MultipartItem>> multipartFiles = new HashMap<>( );
        List<MultipartItem> fileItems = new ArrayList<>( );
        MockMultipartItem file = TemporaryMultipartItemFactory.create( "import_file", "application/csv", "junit.csv" );
        OutputStreamWriter writer = new OutputStreamWriter( file.getOutputStream( ), Charset.forName( "UTF-8" ) );
        writer.write( "test;test;test;test@test.fr;" + AdminUser.ACTIVE_CODE + ";" + Locale.FRANCE + ";0;false;false;;;" );
        writer.close( );
        fileItems.add( file );
        multipartFiles.put( "import_file", fileItems );
        Map<String, String [ ]> parameters = request.getParameterMap( );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, multipartFiles, parameters );
        bean.getImportUsersFromFile( request ); // initialize _importAdminUserService
        AdminUser importedUser = null;
        try
        {
            bean.doImportUsersFromFile( multipartRequest );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            importedUser = AdminUserHome.findUserByLogin( "test" );
            assertNull( importedUser );
        }
        finally
        {
            if ( importedUser != null )
            {
                disposeOfUser( importedUser );
            }
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoInsertRegularExpression( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        request.setParameter( "id_expression", "1" );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        try
        {
            assertNotNull( bean.doInsertRegularExpression( request ) );
        }
        finally
        {
            AdminUserService.doRemoveRegularExpression( 1 );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoInsertRegularExpressionInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        request.setParameter( "id_expression", "1" );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        try
        {
            bean.doInsertRegularExpression( request ); // FIXME not really testing this plugin-regularexpression is not there
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
        finally
        {
            AdminUserService.doRemoveRegularExpression( 1 );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoInsertRegularExpressionNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        request.setParameter( "id_expression", "1" );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        try
        {
            bean.doInsertRegularExpression( request ); // FIXME not really testing this plugin-regularexpression is not there
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // OK
        }
        finally
        {
            AdminUserService.doRemoveRegularExpression( 1 );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyAccountLifeTimeEmails( ) throws AccessDeniedException, UserNotSignedException
    {
        String origEmailSender = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" );
        String origEmailSubject = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" );
        String origEmailBody = DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "email_type", "first" );
        request.setParameter( "email_sender", "junit" );
        request.setParameter( "email_subject", "junit" );
        request.setParameter( "email_body", "junit" );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/user/ModifyAccountLifeTimeEmails.jsp" ) );
        try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            bean.doModifyAccountLifeTimeEmails( request );
            assertEquals( 1, capture.messages( Level.INFO ).size( ) );
            assertTrue( capture.messages( Level.INFO ).get( 0 ).contains( "lutece.admin.modifyAccountLifeTimeEmail" )
                    && capture.messages( Level.INFO ).get( 0 ).contains( "{\"template\":\"core_first_alert_mail\"}" ), capture.messages( Level.INFO ).get( 0 ) );
            assertEquals( "junit", AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" ) );
            assertEquals( "junit", AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" ) );
            assertEquals( "junit", DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" ) );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_sender", origEmailSender );
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_subject", origEmailSubject );
            DatabaseTemplateService.updateTemplate( "core_first_alert_mail", origEmailBody );
        }
    }
    @Test
    public void testDoModifyAccountLifeTimeEmailsInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        String origEmailSender = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" );
        String origEmailSubject = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" );
        String origEmailBody = DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "email_type", "first" );
        request.setParameter( "email_sender", "junit" );
        request.setParameter( "email_subject", "junit" );
        request.setParameter( "email_body", "junit" );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) + "b" );
        try
        {
            bean.doModifyAccountLifeTimeEmails( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailSender, AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" ) );
            assertEquals( origEmailSubject, AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" ) );
            assertEquals( origEmailBody, DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" ) );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_sender", origEmailSender );
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_subject", origEmailSubject );
            DatabaseTemplateService.updateTemplate( "core_first_alert_mail", origEmailBody );
        }
    }
    @Test
    public void testDoModifyAccountLifeTimeEmailsNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        String origEmailSender = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" );
        String origEmailSubject = AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" );
        String origEmailBody = DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the user holds the permission to manage the advanced parameters
        registerAdminUserAdmin( request );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "email_type", "first" );
        request.setParameter( "email_sender", "junit" );
        request.setParameter( "email_subject", "junit" );
        request.setParameter( "email_body", "junit" );
        try
        {
            bean.doModifyAccountLifeTimeEmails( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailSender, AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_sender" ) );
            assertEquals( origEmailSubject, AdminUserService.getSecurityParameter( "core.advanced_parameters.first_alert_mail_subject" ) );
            assertEquals( origEmailBody, DatabaseTemplateService.getTemplateFromKey( "core_first_alert_mail" ) );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_sender", origEmailSender );
            AdminUserService.updateSecurityParameter( "core.advanced_parameters.first_alert_mail_subject", origEmailSubject );
            DatabaseTemplateService.updateTemplate( "core_first_alert_mail", origEmailBody );
        }
    }
    @Test
    public void testDoModifyDefaultUserParameterValues( ) throws AccessDeniedException, UserNotSignedException
    {
        String origDefaultStatus = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS );
        String origDefaultLevel = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL );
        String origDefaultNotification = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION );
        String origDefaultLanguage = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "status", Integer.toString( AdminUser.ANONYMIZED_CODE ) );
        request.setParameter( "user_level", "10" );
        request.setParameter( "notify_user", "false" );
        request.setParameter( "language", Locale.CANADA_FRENCH.toString( ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
        try
        {
            bean.doModifyDefaultUserParameterValues( request );
            assertEquals( Integer.toString( AdminUser.ANONYMIZED_CODE ), DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS ) );
            assertEquals( "10", DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL ) );
            assertEquals( "false", DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION ) );
            assertEquals( Locale.CANADA_FRENCH.toString( ), DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_STATUS, origDefaultStatus );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LEVEL, origDefaultLevel );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION, origDefaultNotification );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE, origDefaultLanguage );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyDefaultUserParameterValuesInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        String origDefaultStatus = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS );
        String origDefaultLevel = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL );
        String origDefaultNotification = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION );
        String origDefaultLanguage = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "status", Integer.toString( AdminUser.ANONYMIZED_CODE ) );
        request.setParameter( "user_level", "10" );
        request.setParameter( "notify_user", "false" );
        request.setParameter( "language", Locale.CANADA_FRENCH.toString( ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
        try
        {
            bean.doModifyDefaultUserParameterValues( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origDefaultStatus, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS ) );
            assertEquals( origDefaultLevel, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL ) );
            assertEquals( origDefaultNotification, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION ) );
            assertEquals( origDefaultLanguage, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_STATUS, origDefaultStatus );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LEVEL, origDefaultLevel );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION, origDefaultNotification );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE, origDefaultLanguage );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyDefaultUserParameterValuesNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        String origDefaultStatus = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS );
        String origDefaultLevel = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL );
        String origDefaultNotification = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION );
        String origDefaultLanguage = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "status", Integer.toString( AdminUser.ANONYMIZED_CODE ) );
        request.setParameter( "user_level", "10" );
        request.setParameter( "notify_user", "false" );
        request.setParameter( "language", Locale.CANADA_FRENCH.toString( ) );
        try
        {
            bean.doModifyDefaultUserParameterValues( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origDefaultStatus, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_STATUS ) );
            assertEquals( origDefaultLevel, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LEVEL ) );
            assertEquals( origDefaultNotification, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION ) );
            assertEquals( origDefaultLanguage, DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_STATUS, origDefaultStatus );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LEVEL, origDefaultLevel );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_NOTIFICATION, origDefaultNotification );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_DEFAULT_USER_LANGUAGE, origDefaultLanguage );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyDefaultUserSecurityValues( ) throws AccessDeniedException, UserNotSignedException
    {
        assertFalse( "Test does not account for advanced security parameters",
                AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        boolean origForceChangePasswordReinit = Boolean
                .parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) );
        int origPasswordMinimumLength = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH );
        int origResetTokenValidity = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY );
        boolean origLockResetTokenToSession = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION );
        int origAccountLifeTime = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME );
        int origTimeBeforeAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT );
        int origNbAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT );
        int origTimeBetweenAlertsAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT );
        int origAccessFailuresMax = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int origAccessFailuresInterval = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        String origBannedDomainNames = AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
        request.setParameter( "force_change_password_reinit", origForceChangePasswordReinit ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "password_minimum_length", Integer.toString( origPasswordMinimumLength + 1 ) );
        request.setParameter( "reset_token_validity", Integer.toString( origResetTokenValidity + 1 ) );
        request.setParameter( "lock_reset_token_to_session", origLockResetTokenToSession ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "account_life_time", Integer.toString( origAccountLifeTime + 1 ) );
        request.setParameter( "time_before_alert_account", Integer.toString( origTimeBeforeAlertAccount + 1 ) );
        request.setParameter( "nb_alert_account", Integer.toString( origNbAlertAccount + 1 ) );
        request.setParameter( "time_between_alerts_account", Integer.toString( origTimeBetweenAlertsAccount + 1 ) );
        request.setParameter( "access_failures_max", Integer.toString( origAccessFailuresMax + 1 ) );
        request.setParameter( "access_failures_interval", Integer.toString( origAccessFailuresInterval + 1 ) );
        request.setParameter( "banned_domain_names", origBannedDomainNames + "b" );
        try
        {
            bean.doModifyDefaultUserSecurityValues( request );
            assertEquals( !origForceChangePasswordReinit,
                    Boolean.parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) ) );
            assertEquals( origPasswordMinimumLength + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH ) );
            assertEquals( origResetTokenValidity + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) );
            assertEquals( !origLockResetTokenToSession, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) );
            assertEquals( origAccountLifeTime + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME ) );
            assertEquals( origTimeBeforeAlertAccount + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT ) );
            assertEquals( origNbAlertAccount + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT ) );
            assertEquals( origTimeBetweenAlertsAccount + 1,
                    AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT ) );
            assertEquals( origAccessFailuresMax + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX ) );
            assertEquals( origAccessFailuresInterval + 1, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL ) );
            assertEquals( origBannedDomainNames + "b", AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, Boolean.toString( origForceChangePasswordReinit ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH, Integer.toString( origPasswordMinimumLength ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY, Integer.toString( origResetTokenValidity ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, Boolean.toString( origLockResetTokenToSession ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME, Integer.toString( origAccountLifeTime ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT, Integer.toString( origTimeBeforeAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT, Integer.toString( origNbAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT, Integer.toString( origTimeBetweenAlertsAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, Integer.toString( origAccessFailuresMax ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, Integer.toString( origAccessFailuresInterval ) );
            AdminUserService.updateLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES, origBannedDomainNames );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyDefaultUserSecurityValuesStoresUncheckedBoxesAsFalse( ) throws AccessDeniedException, UserNotSignedException
    {
        String origForceChangePasswordReinit = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT );
        String origLockResetTokenToSession = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION );
        int origPasswordMinimumLength = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH );
        int origResetTokenValidity = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY );
        int origAccountLifeTime = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME );
        int origTimeBeforeAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT );
        int origNbAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT );
        int origTimeBetweenAlertsAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT );
        int origAccessFailuresMax = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int origAccessFailuresInterval = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        String origBannedDomainNames = AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
        // the check boxes are not checked: they are not posted
        request.setParameter( "password_minimum_length", Integer.toString( origPasswordMinimumLength ) );
        request.setParameter( "reset_token_validity", Integer.toString( origResetTokenValidity ) );
        request.setParameter( "account_life_time", Integer.toString( origAccountLifeTime ) );
        request.setParameter( "time_before_alert_account", Integer.toString( origTimeBeforeAlertAccount ) );
        request.setParameter( "nb_alert_account", Integer.toString( origNbAlertAccount ) );
        request.setParameter( "time_between_alerts_account", Integer.toString( origTimeBetweenAlertsAccount ) );
        request.setParameter( "access_failures_max", Integer.toString( origAccessFailuresMax ) );
        request.setParameter( "access_failures_interval", Integer.toString( origAccessFailuresInterval ) );
        request.setParameter( "banned_domain_names", origBannedDomainNames );
        try
        {
            bean.doModifyDefaultUserSecurityValues( request );
            assertEquals( "false", DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) );
            assertEquals( "false", DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, origForceChangePasswordReinit );
            DefaultUserParameterHome.update( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, origLockResetTokenToSession );
            disposeOfUser( user );
        }
    }

    @Test
    public void testDoModifyDefaultUserSecurityValuesInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        assertFalse( "Test does not account for advanced security parameters",
                AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        boolean origForceChangePasswordReinit = Boolean
                .parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) );
        int origPasswordMinimumLength = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH );
        int origResetTokenValidity = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY );
        boolean origLockResetTokenToSession = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION );
        int origAccountLifeTime = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME );
        int origTimeBeforeAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT );
        int origNbAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT );
        int origTimeBetweenAlertsAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT );
        int origAccessFailuresMax = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int origAccessFailuresInterval = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        String origBannedDomainNames = AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
        request.setParameter( "force_change_password_reinit", origForceChangePasswordReinit ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "password_minimum_length", Integer.toString( origPasswordMinimumLength + 1 ) );
        request.setParameter( "reset_token_validity", Integer.toString( origResetTokenValidity + 1 ) );
        request.setParameter( "lock_reset_token_to_session", origLockResetTokenToSession ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "account_life_time", Integer.toString( origAccountLifeTime + 1 ) );
        request.setParameter( "time_before_alert_account", Integer.toString( origTimeBeforeAlertAccount + 1 ) );
        request.setParameter( "nb_alert_account", Integer.toString( origNbAlertAccount + 1 ) );
        request.setParameter( "time_between_alerts_account", Integer.toString( origTimeBetweenAlertsAccount + 1 ) );
        request.setParameter( "access_failures_max", Integer.toString( origAccessFailuresMax + 1 ) );
        request.setParameter( "access_failures_interval", Integer.toString( origAccessFailuresInterval + 1 ) );
        request.setParameter( "banned_domain_names", origBannedDomainNames + "b" );
        try
        {
            bean.doModifyDefaultUserSecurityValues( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origForceChangePasswordReinit,
                    Boolean.parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) ) );
            assertEquals( origPasswordMinimumLength, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH ) );
            assertEquals( origResetTokenValidity, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) );
            assertEquals( origLockResetTokenToSession, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) );
            assertEquals( origAccountLifeTime, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME ) );
            assertEquals( origTimeBeforeAlertAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT ) );
            assertEquals( origNbAlertAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT ) );
            assertEquals( origTimeBetweenAlertsAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT ) );
            assertEquals( origAccessFailuresMax, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX ) );
            assertEquals( origAccessFailuresInterval, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL ) );
            assertEquals( origBannedDomainNames, AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, Boolean.toString( origForceChangePasswordReinit ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH, Integer.toString( origPasswordMinimumLength ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY, Integer.toString( origResetTokenValidity ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, Boolean.toString( origLockResetTokenToSession ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME, Integer.toString( origAccountLifeTime ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT, Integer.toString( origTimeBeforeAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT, Integer.toString( origNbAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT, Integer.toString( origTimeBetweenAlertsAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, Integer.toString( origAccessFailuresMax ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, Integer.toString( origAccessFailuresInterval ) );
            AdminUserService.updateLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES, origBannedDomainNames );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyDefaultUserSecurityValuesNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        assertFalse( "Test does not account for advanced security parameters",
                AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        boolean origForceChangePasswordReinit = Boolean
                .parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) );
        int origPasswordMinimumLength = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH );
        int origResetTokenValidity = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY );
        boolean origLockResetTokenToSession = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION );
        int origAccountLifeTime = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME );
        int origTimeBeforeAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT );
        int origNbAlertAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT );
        int origTimeBetweenAlertsAccount = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT );
        int origAccessFailuresMax = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int origAccessFailuresInterval = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        String origBannedDomainNames = AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "force_change_password_reinit", origForceChangePasswordReinit ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "password_minimum_length", Integer.toString( origPasswordMinimumLength + 1 ) );
        request.setParameter( "reset_token_validity", Integer.toString( origResetTokenValidity + 1 ) );
        request.setParameter( "lock_reset_token_to_session", origLockResetTokenToSession ? Boolean.FALSE.toString( ) : Boolean.TRUE.toString( ) );
        request.setParameter( "account_life_time", Integer.toString( origAccountLifeTime + 1 ) );
        request.setParameter( "time_before_alert_account", Integer.toString( origTimeBeforeAlertAccount + 1 ) );
        request.setParameter( "nb_alert_account", Integer.toString( origNbAlertAccount + 1 ) );
        request.setParameter( "time_between_alerts_account", Integer.toString( origTimeBetweenAlertsAccount + 1 ) );
        request.setParameter( "access_failures_max", Integer.toString( origAccessFailuresMax + 1 ) );
        request.setParameter( "access_failures_interval", Integer.toString( origAccessFailuresInterval + 1 ) );
        request.setParameter( "banned_domain_names", origBannedDomainNames + "b" );
        try
        {
            bean.doModifyDefaultUserSecurityValues( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origForceChangePasswordReinit,
                    Boolean.parseBoolean( DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT ) ) );
            assertEquals( origPasswordMinimumLength, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH ) );
            assertEquals( origResetTokenValidity, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) );
            assertEquals( origLockResetTokenToSession, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) );
            assertEquals( origAccountLifeTime, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME ) );
            assertEquals( origTimeBeforeAlertAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT ) );
            assertEquals( origNbAlertAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT ) );
            assertEquals( origTimeBetweenAlertsAccount, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT ) );
            assertEquals( origAccessFailuresMax, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX ) );
            assertEquals( origAccessFailuresInterval, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL ) );
            assertEquals( origBannedDomainNames, AdminUserService.getLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES ) );
        }
        finally
        {
            DefaultUserParameterHome.update( AdminUserService.DSKEY_FORCE_CHANGE_PASSWORD_REINIT, Boolean.toString( origForceChangePasswordReinit ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH, Integer.toString( origPasswordMinimumLength ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY, Integer.toString( origResetTokenValidity ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION, Boolean.toString( origLockResetTokenToSession ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCOUNT_LIFE_TIME, Integer.toString( origAccountLifeTime ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BEFORE_ALERT_ACCOUNT, Integer.toString( origTimeBeforeAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_NB_ALERT_ACCOUNT, Integer.toString( origNbAlertAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_TIME_BETWEEN_ALERTS_ACCOUNT, Integer.toString( origTimeBetweenAlertsAccount ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, Integer.toString( origAccessFailuresMax ) );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, Integer.toString( origAccessFailuresInterval ) );
            AdminUserService.updateLargeSecurityParameter( AdminUserService.DSKEY_BANNED_DOMAIN_NAMES, origBannedDomainNames );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyEmailPattern( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
        request.setParameter( "is_email_pattern_set_manually", Boolean.FALSE.toString( ) );
        request.setParameter( "email_pattern", origEmailPattern + "b" );
        try
        {
            bean.doModifyEmailPattern( request );
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
            assertTrue( isEmailPatternSetManually( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }

    /**
     * FIXME copied from AdminUserService Get the default email pattern defined in the <b>lutece.properties</b>.
     * 
     * @return the default email pattern
     */
    private static String getDefaultEmailPattern( )
    {
        return AppPropertiesService.getProperty( "lutece.email.pattern" );
    }

    /**
     * FIXME copied from AdminUserService Get the AdminUser email pattern that is stored in <b>'core_user_parameter.email_pattern'</b>. <br>
     * If it does not exist, then it will retrieve the value in the <b>lutece.properties</b> file (parameter <b>email.pattern</b>)
     * 
     * @return the AdminUser email pattern
     */
    private static String getEmailPattern( )
    {
        String strEmailPattern = getDefaultEmailPattern( );
        String emailPattern = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_EMAIL_PATTERN );

        if ( emailPattern != null )
        {
            strEmailPattern = emailPattern;
        }

        return strEmailPattern;
    }

    /**
     * FIXME copied from AdminUserService Check whether the email pattern is set manually or by a set of rules from the plugin-regularexpression.
     * 
     * @return true if it is set manually, false otherwise
     */
    private static boolean isEmailPatternSetManually( )
    {
        boolean bIsSetManually = true;

        RegularExpressionService regularExpressionService = CDI.current( ).select( RegularExpressionService.class ).get( );
        if ( regularExpressionService.isAvailable( ) )
        {
            String emailPatternVerifyBy = DefaultUserParameterHome.findByKey( AdminUserService.DSKEY_EMAIL_PATTERN_VERIFY_BY );

            if ( StringUtils.isNotBlank( emailPatternVerifyBy ) )
            {
                bIsSetManually = false;
            }
        }

        return bIsSetManually;
    }
    @Test
    public void testDoModifyEmailPatternInvalidToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
        request.setParameter( "is_email_pattern_set_manually", Boolean.FALSE.toString( ) );
        request.setParameter( "email_pattern", origEmailPattern + "b" );
        try
        {
            bean.doModifyEmailPattern( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailPattern, getEmailPattern( ) );
            assertTrue( isEmailPatternSetManually( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyEmailPatternNoToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
        request.setParameter( "is_email_pattern_set_manually", Boolean.FALSE.toString( ) );
        request.setParameter( "email_pattern", origEmailPattern + "b" );
        try
        {
            bean.doModifyEmailPattern( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailPattern, getEmailPattern( ) );
            assertTrue( isEmailPatternSetManually( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }
    @Test
    public void testGetChangeUseAdvancedSecurityParametersToFalse( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.TRUE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.getChangeUseAdvancedSecurityParameters( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testGetChangeUseAdvancedSecurityParametersToTrue( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.FALSE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.getChangeUseAdvancedSecurityParameters( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoRemoveAdvancedSecurityParameters( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.TRUE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            registerAdminUserAdmin( request );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );

            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            bean.doRemoveAdvancedSecurityParameters( request );
            assertFalse( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoRemoveAdvancedSecurityParametersInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.TRUE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
            bean.doRemoveAdvancedSecurityParameters( request );
            fail( "should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoRemoveAdvancedSecurityParametersNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.TRUE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doRemoveAdvancedSecurityParameters( request );
            fail( "should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoUseAdvancedSecurityParameters( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.FALSE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            registerAdminUserAdmin( request );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );

            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            bean.doUseAdvancedSecurityParameters( request );
            assertTrue( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoUseAdvancedSecurityParametersInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.FALSE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
            bean.doUseAdvancedSecurityParameters( request );
            fail( "should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoUseAdvancedSecurityParametersNoToken( ) throws AccessDeniedException, UserNotSignedException
    {
        boolean origUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS, Boolean.FALSE.toString( ) );
        try
        {
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
    
            // the user holds the permission to manage the advanced parameters
    
            registerAdminUserAdmin( request );
    
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            bean.doUseAdvancedSecurityParameters( request );
            fail( "should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );
        }
        finally
        {
            if ( origUseAdvancedSecurityParameters )
            {
                AdminUserService.useAdvancedSecurityParameters( );
            }
            else
            {
                AdminUserService.removeAdvancedSecurityParameters( );
            }
        }
    }
    @Test
    public void testDoRemoveRegularExpression( ) throws AccessDeniedException, UserNotSignedException
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_expression", "1" );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            assertNotNull( bean.doRemoveRegularExpression( request ) );
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoRemoveRegularExpressionInvalidToken( ) throws AccessDeniedException, UserNotSignedException
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_expression", "1" );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
            bean.doRemoveRegularExpression( request ); // FIXME not really testing this plugin-regularexpression is not there
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // ok
        }
        finally
        {
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoRemoveRegularExpressionNoToken( ) throws AccessDeniedException, UserNotSignedException
    {

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        AdminAuthenticationService.getInstance( ).registerUser( request, user );
        bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
        request.setParameter( "id_expression", "1" );
        try
        {
            bean.doRemoveRegularExpression( request ); // FIXME not really testing this plugin-regularexpression is not there
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            // ok
        }
        finally
        {
            disposeOfUser( user );
        }
    }

    @Test
    public void testDoModifyEmailPatternReset( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );
        AdminUser user = getUserToModify( );
        try
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern + "b", isEmailPatternSetManually( ) );
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            request.setParameter( "reset", "reset" );
            bean.doModifyEmailPattern( request );
            assertEquals( origEmailPattern, getEmailPattern( ) );
            assertTrue( isEmailPatternSetManually( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyEmailPatternResetInvalidToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );
        AdminUserService.doModifyEmailPattern( origEmailPattern + "b", isEmailPatternSetManually( ) );
        AdminUser user = getUserToModify( );
        try
        {
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "ManageAdvancedParameters.jsp" ) + "b" );
            request.setParameter( "reset", "reset" );
            bean.doModifyEmailPattern( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }
    @Test
    public void testDoModifyEmailPatternResetNoToken( ) throws PasswordResetException, AccessDeniedException, UserNotSignedException
    {
        String origEmailPattern = getEmailPattern( );
        assertTrue( "plugin-regularexpression is not there", isEmailPatternSetManually( ) );
        AdminUserService.doModifyEmailPattern( origEmailPattern + "b", isEmailPatternSetManually( ) );
        AdminUser user = getUserToModify( );
        try
        {
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
    
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "reset", "reset" );
            bean.doModifyEmailPattern( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( origEmailPattern + "b", getEmailPattern( ) );
        }
        finally
        {
            AdminUserService.doModifyEmailPattern( origEmailPattern, isEmailPatternSetManually( ) );
            disposeOfUser( user );
        }
    }

    /**
     * register admin adminUser for tests
     * 
     * @param request
     * @throws AccessDeniedException
     * @throws UserNotSignedException
     */
    private void registerAdminUserAdmin( HttpServletRequest request ) throws AccessDeniedException, UserNotSignedException
    {
        AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
    }

    /**
     * The error message of the creation of a user leads back to the creation form when there is no page to go back to
     */
    @Test
    public void testDoCreateAdminUserMissingFieldReturnsToTheCreationScreen( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "jsp/admin/user/CreateUser.jsp" ) );

        bean.doCreateAdminUser( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/user/CreateUser.jsp" ), message.getBackUrl( ) );
    }

    /**
     * The error message of the modification of a user leads back to the modification form of that user when there is no page to go back to
     */
    @Test
    public void testDoModifyAdminUserMissingFieldReturnsToTheModificationScreen( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser userToModify = getUserToModify( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, _administrator );
            request.addParameter( "id_user", Integer.toString( userToModify.getUserId( ) ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ModifyUser.jsp" ) );

            bean.doModifyAdminUser( request );

            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/user/ModifyUser.jsp?id_user=" + userToModify.getUserId( ) ), message.getBackUrl( ) );
        }
        finally
        {
            disposeOfUser( userToModify );
        }
    }

    /**
     * The modification form keeps the status of an expired or anonymized account unless « enabled » or « disabled » is chosen
     */
    @Test
    public void testPostedStatusKeepsExpiredAndAnonymizedStatus( )
    {
        AdminUser expired = new AdminUser( );
        expired.setStatus( AdminUser.EXPIRED_CODE );
        AdminUser anonymized = new AdminUser( );
        anonymized.setStatus( AdminUser.ANONYMIZED_CODE );

        assertEquals( AdminUser.EXPIRED_CODE, AdminUserJspBean.getPostedStatus( "5", expired ) );
        assertEquals( AdminUser.ANONYMIZED_CODE, AdminUserJspBean.getPostedStatus( "10", anonymized ) );
        assertEquals( AdminUser.ANONYMIZED_CODE, AdminUserJspBean.getPostedStatus( null, anonymized ) );
        // a forged status is ignored
        assertEquals( AdminUser.EXPIRED_CODE, AdminUserJspBean.getPostedStatus( "10", expired ) );
        // the administrator may still enable or disable the account
        assertEquals( AdminUser.ACTIVE_CODE, AdminUserJspBean.getPostedStatus( "0", expired ) );
        assertEquals( AdminUser.NOT_ACTIVE_CODE, AdminUserJspBean.getPostedStatus( "1", anonymized ) );
    }

    /**
     * A user manager without the permission to manage the advanced parameters can neither switch the advanced security parameters, nor change the
     * anonymized fields, nor read or write the life time e-mails, even with a valid token
     */
    @Test
    public void testAdvancedParametersActionsNeedThePermission( ) throws AccessDeniedException, UserNotSignedException
    {
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( );
        String randomName = "User_" + new SecureRandom( ).nextLong( );
        user.setAccessCode( randomName );
        user.setFirstName( randomName );
        user.setLastName( randomName );
        user.setEmail( randomName + "@lutece.fr" );
        user.setUserLevel( 2 );
        user.setStatus( AdminUser.ACTIVE_CODE );
        user.setPassword( passwordFactory.getPasswordFromCleartext( "PASSWORD" ) );
        AdminUserHome.create( user );
        AdminUserHome.createRightForUser( user.getUserId( ), RIGHT_CORE_USERS_MANAGEMENT );
        boolean bUseAdvanced = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        String strSubject = DefaultUserParameterHome.findByKey( "core.advanced_parameters.first_alert_mail_subject" );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );

            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doUseAdvancedSecurityParameters( request ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doRemoveAdvancedSecurityParameters( request ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.getChangeUseAdvancedSecurityParameters( request ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.getChangeFieldAnonymizeAdminUsers( request ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doChangeFieldAnonymizeAdminUsers( request ) );
            assertEquals( bUseAdvanced, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS ) );

            MockHttpServletRequest requestMail = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( requestMail, AdminUserHome.findByPrimaryKey( user.getUserId( ) ) );
            requestMail.addParameter( "email_type", "first" );
            requestMail.addParameter( "email_subject", "junit" );
            requestMail.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( requestMail, "jsp/admin/user/ModifyAccountLifeTimeEmails.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.getModifyAccountLifeTimeEmails( requestMail ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyAccountLifeTimeEmails( requestMail ) );
            assertEquals( strSubject, DefaultUserParameterHome.findByKey( "core.advanced_parameters.first_alert_mail_subject" ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user );
        }
    }

    /**
     * Create an admin user in the database, with the right to manage the users and the given RBAC roles, as loaded at login
     */
    private AdminUser createManagedUser( int nLevel, String strWorkgroupKey, String... roles )
    {
        String randomName = "User_" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( );
        user.setAccessCode( randomName );
        user.setFirstName( randomName );
        user.setLastName( randomName );
        user.setEmail( randomName + "@lutece.fr" );
        user.setUserLevel( nLevel );
        user.setStatus( AdminUser.ACTIVE_CODE );
        user.setWorkgroupKey( strWorkgroupKey );
        user.setPassword( passwordFactory.getPasswordFromCleartext( "PASSWORD" ) );
        AdminUserHome.create( user );
        AdminUserHome.createRightForUser( user.getUserId( ), RIGHT_CORE_USERS_MANAGEMENT );
        for ( String strRole : roles )
        {
            AdminUserHome.createRoleForUser( user.getUserId( ), strRole );
        }
        AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
        stored.setRoles( AdminUserHome.getRolesListForUser( user.getUserId( ) ) );
        stored.setRights( AdminUserHome.getRightsListForUser( user.getUserId( ) ) );
        return stored;
    }

    private AdminWorkgroup createWorkgroup( )
    {
        AdminWorkgroup workgroup = new AdminWorkgroup( );
        workgroup.setKey( "wg" + Long.toHexString( new SecureRandom( ).nextLong( ) ) );
        workgroup.setDescription( workgroup.getKey( ) );
        AdminWorkgroupHome.create( workgroup );
        return workgroup;
    }

    private void disposeOfWorkgroup( AdminWorkgroup workgroup )
    {
        AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
        AdminWorkgroupHome.remove( workgroup.getKey( ) );
    }

    /**
     * A user manager who is not an administrator gives or takes away only the roles he holds; the other roles of the user are kept
     */
    /**
     * The second insertion of the same right is refused by the database: the user keeps the rights he had
     */
    @Test
    public void testDoModifyAdminUserRightsFailureChangesNothing( ) throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserToModify( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, user );
            String strNewRight = RightHome.getRightsList( ).stream( ).map( Right::getId ).filter( strId -> !AdminUserHome.hasRight( user, strId ) )
                    .findFirst( ).orElseThrow( );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( "right", strNewRight );
            request.addParameter( "right", strNewRight );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRights.jsp" ) );

            bean.doModifyAdminUserRights( request );

            assertEquals( AdminMessage.TYPE_ERROR, AdminMessageService.getMessage( request ).getType( ) );
            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertTrue( AdminUserHome.hasRight( stored, RIGHT_CORE_USERS_MANAGEMENT ), "the former right is kept" );
            assertFalse( AdminUserHome.hasRight( stored, strNewRight ), "nothing of the failed change is saved" );
            assertTrue( fr.paris.lutece.portal.service.admin.AdminUserCredentialsService.instance( ).getCredentials( user.getUserId( ) ).rights( )
                    .contains( RIGHT_CORE_USERS_MANAGEMENT ), "the cache holds the rights of the database" );
        }
        finally
        {
            disposeOfUser( user );
        }
    }

    /**
     * The commit is refused by the database: the change is not told as saved, and no transaction stays open
     */
    @Test
    public void testCommitRefusedByTheDatabase( ) throws Exception
    {
        java.lang.reflect.Field field = fr.paris.lutece.util.sql.Transaction.class.getDeclaredField( "_connection" );
        field.setAccessible( true );
        java.util.concurrent.atomic.AtomicBoolean refused = new java.util.concurrent.atomic.AtomicBoolean( );

        assertFalse( AdminUserJspBean.saveInOneTransaction( -1, "test", ( ) -> {
            try
            {
                Object transaction = fr.paris.lutece.util.sql.TransactionManager.getCurrentTransaction( null );
                java.sql.Connection connection = (java.sql.Connection) field.get( transaction );
                field.set( transaction, java.lang.reflect.Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                        java.sql.Connection.class
                }, ( proxy, method, args ) -> {
                    // only this commit is refused: the connection goes back to the pool
                    if ( "commit".equals( method.getName( ) ) && refused.compareAndSet( false, true ) )
                    {
                        throw new java.sql.SQLException( "refused by the test", "40001" );
                    }
                    return method.invoke( connection, args );
                } ) );
            }
            catch( IllegalAccessException e )
            {
                throw new AssertionError( e );
            }
        } ) );
        assertTrue( refused.get( ) );
        assertNull( fr.paris.lutece.util.sql.TransactionManager.getCurrentTransaction( null ) );
    }

    /**
     * The transaction is already closed at the commit: the change is not told as saved, and no transaction stays open
     */
    @Test
    public void testFailureOfTheCommitIsTold( ) throws Exception
    {
        java.lang.reflect.Field field = fr.paris.lutece.util.sql.Transaction.class.getDeclaredField( "_connection" );
        field.setAccessible( true );
        java.util.concurrent.atomic.AtomicReference<java.sql.Connection> connection = new java.util.concurrent.atomic.AtomicReference<>( );

        assertFalse( AdminUserJspBean.saveInOneTransaction( -1, "test", ( ) -> {
            try
            {
                // without its connection, the transaction cannot be committed
                Object transaction = fr.paris.lutece.util.sql.TransactionManager.getCurrentTransaction( null );
                connection.set( (java.sql.Connection) field.get( transaction ) );
                field.set( transaction, null );
            }
            catch( IllegalAccessException e )
            {
                throw new AssertionError( e );
            }
        } ) );
        assertNull( fr.paris.lutece.util.sql.TransactionManager.getCurrentTransaction( null ) );

        connection.get( ).rollback( );
        connection.get( ).setAutoCommit( true );
        fr.paris.lutece.portal.service.database.AppConnectionService.getDefaultConnectionService( ).freeConnection( connection.get( ) );
    }

    /**
     * An Error goes up, and no transaction stays open for the next request of the thread
     */
    @Test
    public void testAnErrorLeavesNoOpenTransaction( )
    {
        assertThrows( NoClassDefFoundError.class, ( ) -> AdminUserJspBean.saveInOneTransaction( -1, "test", ( ) -> {
            throw new NoClassDefFoundError( "test" );
        } ) );
        assertNull( fr.paris.lutece.util.sql.TransactionManager.getCurrentTransaction( null ) );
    }

    @Test
    public void testDoModifyAdminUserRolesGivesOnlyTheRolesOfTheManager( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser manager = createManagedUser( 1, null, "all_site_manager" );
        AdminUser user = createManagedUser( 2, null, "theme_manager" );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, manager );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( "roles", "all_site_manager" );
            request.addParameter( "roles", "super_admin" );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserRoles.jsp" ) );

            bean.doModifyAdminUserRoles( request );

            AdminUser stored = AdminUserHome.findByPrimaryKey( user.getUserId( ) );
            assertTrue( AdminUserHome.hasRole( stored, "all_site_manager" ), "role of the manager given" );
            assertFalse( AdminUserHome.hasRole( stored, "super_admin" ), "role the manager does not hold refused" );
            assertTrue( AdminUserHome.hasRole( stored, "theme_manager" ), "role the manager does not hold kept" );
        }
        finally
        {
            disposeOfUser( user );
            disposeOfUser( manager );
        }
    }

    /**
     * A user manager puts a user only in the workgroups he is a member of, the ones his form offers
     */
    @Test
    public void testDoModifyAdminUserWorkgroupsOnlyTheWorkgroupsOfTheManager( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminWorkgroup own = createWorkgroup( );
        AdminWorkgroup foreign = createWorkgroup( );
        AdminUser manager = createManagedUser( 1, null );
        AdminUser user = createManagedUser( 2, null );
        try
        {
            AdminWorkgroupHome.addUserForWorkgroup( manager, own.getKey( ) );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, manager );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.addParameter( "workgroup", own.getKey( ) );
            request.addParameter( "workgroup", foreign.getKey( ) );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/user/ManageUserWorkgroups.jsp" ) );

            bean.doModifyAdminUserWorkgroups( request );

            assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, own.getKey( ) ), "workgroup of the manager given" );
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, foreign.getKey( ) ), "foreign workgroup refused" );
        }
        finally
        {
            disposeOfWorkgroup( own );
            disposeOfWorkgroup( foreign );
            disposeOfUser( user );
            disposeOfUser( manager );
        }
    }

    /**
     * A user hidden from the manager by its workgroup is not modifiable by its id either
     */
    @Test
    public void testDoModifyAdminUserPasswordOfAUserHiddenByItsWorkgroup( ) throws AccessDeniedException, UserNotSignedException
    {
        AdminWorkgroup workgroup = createWorkgroup( );
        AdminUser manager = createManagedUser( 1, null );
        AdminUser user = createManagedUser( 2, workgroup.getKey( ) );
        try
        {
            assertEquals( workgroup.getKey( ), AdminUserHome.findByPrimaryKey( user.getUserId( ) ).getWorkgroupKey( ), "user attached to the workgroup" );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, manager );
            request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
            request.setParameter( "first_password", "CHANGEDCHANGED" );
            request.setParameter( "second_password", "CHANGEDCHANGED" );
            request.setParameter( "token", _securityTokenService.getToken( request, "portal.users.modify_user_password.pageTitle" ) );

            assertThrows( AccessDeniedException.class, ( ) -> {
                bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
                bean.doModifyAdminUserPassword( request );
            } );
            assertFalse( AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) ).getPassword( ).check( "CHANGEDCHANGED" ) );
        }
        finally
        {
            disposeOfWorkgroup( workgroup );
            disposeOfUser( user );
            disposeOfUser( manager );
        }
    }

    /**
     * The users export holds the users the manager sees in the list, not the others
     */
    @Test
    public void testDoExportUsersOnlyTheUsersOfTheList( ) throws Exception
    {
        AdminWorkgroup workgroup = createWorkgroup( );
        AdminUser manager = createManagedUser( 1, null, "all_site_manager" );
        AdminUser visible = createManagedUser( 2, null );
        AdminUser hidden = createManagedUser( 2, workgroup.getKey( ) );
        AdminUser higher = createManagedUser( 0, null );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminAuthenticationService.getInstance( ).registerUser( request, manager );
            bean.init( request, RIGHT_CORE_USERS_MANAGEMENT );
            fr.paris.lutece.test.mocks.MockHttpServletResponse response = new fr.paris.lutece.test.mocks.MockHttpServletResponse( );

            request.setParameter( "export_roles", "true" );
            String strLine;

            try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
            {
                bean.doExportUsers( request, response );
                assertEquals( 1, capture.messages( Level.INFO ).size( ) );
                strLine = capture.messages( Level.INFO ).get( 0 );
            }

            String strCsv = response.getContentAsString( );
            assertTrue( strLine.contains( "|READ|lutece.admin.exportAdminUsers|" ), strLine );
            assertTrue( strLine.contains( "\"with_attributes\":false,\"with_rights\":false,\"with_roles\":true,\"with_workgroups\":false" ), strLine );
            assertTrue( strLine.matches( "(?s).*\"users\":[1-9]\\d*,.*" ), strLine );
            assertFalse( strLine.contains( visible.getAccessCode( ) ), "no login of the exported accounts" );
            assertTrue( strCsv.contains( visible.getAccessCode( ) ), "user of the list exported" );
            assertFalse( strCsv.contains( hidden.getAccessCode( ) ), "user hidden by its workgroup not exported" );
            assertFalse( strCsv.contains( higher.getAccessCode( ) ), "user of a higher level not exported" );
            assertFalse( strCsv.contains( manager.getAccessCode( ) ), "the manager himself, absent from the list, not exported" );
        }
        finally
        {
            disposeOfWorkgroup( workgroup );
            disposeOfUser( higher );
            disposeOfUser( hidden );
            disposeOfUser( visible );
            disposeOfUser( manager );
        }
    }

    /**
     * The trace of a modified account names the sensitive fields, never their values
     */
    @Test
    public void testChangedFields( )
    {
        AdminUser before = new AdminUser( );
        before.setAccessCode( "a" );
        before.setEmail( "a@junit.fr" );
        before.setUserLevel( 2 );
        before.setStatus( 0 );
        AdminUser after = new AdminUser( );
        after.setAccessCode( "a" );
        after.setEmail( "a@junit.fr" );
        after.setUserLevel( 2 );

        assertTrue( AdminUserJspBean.getChangedFields( before, after, 0 ).isEmpty( ) );

        after.setAccessCode( "b" );
        after.setEmail( null );
        after.setUserLevel( 1 );
        assertEquals( java.util.List.of( "access_code", "email", "level", "status" ), AdminUserJspBean.getChangedFields( before, after, 1 ) );
    }
}
