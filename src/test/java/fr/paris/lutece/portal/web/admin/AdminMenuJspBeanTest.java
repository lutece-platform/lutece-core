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
package fr.paris.lutece.portal.web.admin;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.right.FeatureGroup;
import fr.paris.lutece.portal.business.right.FeatureGroupHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.IAdminUserDAO;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.business.user.menu.AccessibilityModeAdminUserMenuItemProvider;
import fr.paris.lutece.portal.business.user.menu.LanguageAdminUserMenuItemProvider;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.prefs.AdminUserPreferencesService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.portal.business.dashboard.DashboardHome;
import fr.paris.lutece.portal.service.dashboard.IDashboardComponent;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;
import jakarta.inject.Inject;

/**
 * AdminMenuJspBeanTest Test Class
 *
 */
public class AdminMenuJspBeanTest extends LuteceTestCase
{
    private static final String TEMPLATE_PASSWORD = "admin/user/modify_password_default_module.html";
    private static final String PARAMETER_LANGUAGE = "language";
    private static final String TEST_USER_ACCESS_CODE = "admin";
    private static final String TEST_USER_PASSWORD = "admin";
    private static final String TEST_LANGUAGE = "en";
    private @Inject IPasswordFactory passwordFactory;
    private @Inject IAdminUserDAO adminUserDAO;
    private @Inject AdminMenuJspBean instance;
    private @Inject ISecurityTokenService _securityTokenService;
    
    AdminUser _user = new AdminUser( );

    {
        _user.setFirstName( "first_name" );
        _user.setLastName( "last_name" );
    }

    /**
     * Test of getAdminMenuHeader method, of class fr.paris.lutece.portal.web.admin.AdminMenuJspBean.
     */
    @Test
    public void testGetAdminMenuHeader( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );

        
        assertNotNull( instance.getAdminMenuHeader( request ) );
    }

    /**
     * Test that getAdminMenuHeader hides the features of plugins that are not deployed.
     */
    @Test
    public void testGetAdminMenuHeaderHidesMissingPluginFeatures( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        getUser( request );

        List<FeatureGroup> listFeatureGroups = FeatureGroupHome.getFeatureGroupsList( );
        assertFalse( listFeatureGroups.isEmpty( ) );

        String strFeatureGroup = listFeatureGroups.get( 0 ).getId( );
        Right missingPluginRight = createRight( "TEST_MISSING_PLUGIN_RIGHT", "missingplugin", strFeatureGroup );
        Right coreRight = createRight( "TEST_CORE_RIGHT", "", strFeatureGroup );
        Right corePluginNameRight = createRight( "TEST_CORE_PLUGIN_NAME_RIGHT", "core", strFeatureGroup );
        Right externalRight = createRight( "TEST_EXTERNAL_RIGHT", "missingplugin", strFeatureGroup );
        externalRight.setExternalFeature( true );

        Map<String, Right> rights = new HashMap<>( _user.getRights( ) );
        rights.put( missingPluginRight.getId( ), missingPluginRight );
        rights.put( coreRight.getId( ), coreRight );
        rights.put( corePluginNameRight.getId( ), corePluginNameRight );
        rights.put( externalRight.getId( ), externalRight );
        _user.setRights( rights );
        AdminUserUtils.registerAdminUser( request, _user );

        String strHeader = instance.getAdminMenuHeader( request );

        assertFalse( strHeader.contains( missingPluginRight.getUrl( ) ) );
        assertTrue( strHeader.contains( coreRight.getUrl( ) ) );
        assertTrue( strHeader.contains( corePluginNameRight.getUrl( ) ) );
        assertTrue( strHeader.contains( externalRight.getUrl( ) ) );
    }

    private Right createRight( String strId, String strPluginName, String strFeatureGroup )
    {
        Right right = new Right( );
        right.setId( strId );
        right.setNameKey( "portal.users.adminFeature.users_management.name" );
        right.setUrl( "jsp/admin/" + strId + ".jsp" );
        right.setPluginName( strPluginName );
        right.setFeatureGroup( strFeatureGroup );
        right.setLevel( 0 );

        return right;
    }

    /**
     * Test of getAdminMenuUser method, of class fr.paris.lutece.portal.web.admin.AdminMenuJspBean.
     */
    @Test
    public void testGetAdminMenuUser( ) throws AccessDeniedException
    {
        System.out.println( "getAdminMenuUser" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );

        
        assertTrue( StringUtils.isNotEmpty( instance.getAdminMenuUser( request ) ) );
    }

    /**
     * Test of doChangeLanguage method, of class fr.paris.lutece.portal.web.admin.AdminMenuJspBean.
     */
    @Test
    public void testDoChangeLanguage( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_LANGUAGE, TEST_LANGUAGE );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, LanguageAdminUserMenuItemProvider.TEMPLATE ) );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        _user.setLocale( Locale.FRANCE );

        Locale localeSTored = _user.getLocale( );

        
        instance.doChangeLanguage( request );
        assertNotSame( localeSTored.getLanguage( ), _user.getLocale( ).getLanguage( ) );
    }
    @Test
    public void testDoChangeLanguageUnknownLanguage( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_LANGUAGE, "\"><b>x</b>" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, LanguageAdminUserMenuItemProvider.TEMPLATE ) );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        _user.setLocale( Locale.FRANCE );

        instance.doChangeLanguage( request );
        assertEquals( Locale.FRANCE, _user.getLocale( ) );
    }

    @Test
    public void testDoChangeLanguageInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_LANGUAGE, TEST_LANGUAGE );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, LanguageAdminUserMenuItemProvider.TEMPLATE ) + "b" );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        _user.setLocale( Locale.FRANCE );

        Locale localeSTored = _user.getLocale( );

        
        try
        {
            instance.doChangeLanguage( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertSame( localeSTored.getLanguage( ), _user.getLocale( ).getLanguage( ) );
        }
    }
    @Test
    public void testDoChangeLanguageNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_LANGUAGE, TEST_LANGUAGE );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        _user.setLocale( Locale.FRANCE );

        Locale localeSTored = _user.getLocale( );

        
        try
        {
            instance.doChangeLanguage( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertSame( localeSTored.getLanguage( ), _user.getLocale( ).getLanguage( ) );
        }
    }

    private void getUser( MockHttpServletRequest request )
    {
        try
        {
            AdminAuthenticationService.getInstance( ).loginUser( request, TEST_USER_ACCESS_CODE, TEST_USER_PASSWORD );
            _user = AdminUserService.getAdminUser( request );
        }
        catch( FailedLoginException ex )
        {
            String strReturn = "../../" + AdminAuthenticationService.getInstance( ).getLoginPageUrl( );
        }
        catch( LoginException ex )
        {
            String strReturn = "../../" + AdminAuthenticationService.getInstance( ).getLoginPageUrl( );
        }
    }
    @Test
    public void testDoModifyDefaultAdminUserPassword( ) throws AccessDeniedException
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );
        String password = "Pa55word!";

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( password ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
        try
        {
            
            // no args
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            instance.doModifyDefaultAdminUserPassword( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            request.addParameter( Parameters.NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.NEW_PASSWORD, password );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.NEW_PASSWORD, password );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.MANDATORY_FIELDS, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            request.addParameter( Parameters.NEW_PASSWORD, password );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.password.confirm.error", Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, "BOGUS" );
            request.addParameter( Parameters.NEW_PASSWORD, password + "_mod" );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.password.wrong.current", Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            request.addParameter( Parameters.NEW_PASSWORD, password );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( "portal.users.message.password.new.equals.current", Locale.FRENCH ),
                    message.getText( Locale.FRENCH ) );

            request = new MockHttpServletRequest( );
            request.getSession( true ).setAttribute( "lutece_admin_user", user );
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
            request.addParameter( Parameters.PASSWORD_CURRENT, password );
            request.addParameter( Parameters.NEW_PASSWORD, password + "_mod" );
            request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/user/modify_password_default_module.html" ) );
            instance.doModifyDefaultAdminUserPassword( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AppPropertiesService.getProperty( "lutece.admin.logout.url" ), message.getUrl( ) );

            List<IPassword> history = AdminUserHome.selectUserPasswordHistory( user.getUserId( ) );
            assertEquals( 1, history.size( ) );
            assertTrue( history.get( 0 ).check( password + "_mod" ) );
        }
        finally
        {
            adminUserDAO.delete( user.getUserId( ) );
            AdminUserHome.removeAllPasswordHistoryForUser( user.getUserId( ) );
        }

    }
    @Test
    public void testDoModifyDefaultAdminUserPasswordInvalidToken( ) throws AccessDeniedException
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );
        String password = "Pa55word!";

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( password ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
        
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", user );
        request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", user );
        request.addParameter( Parameters.PASSWORD_CURRENT, password );
        request.addParameter( Parameters.NEW_PASSWORD, password + "_mod" );
        request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/user/modify_password_default_module.html" ) + "b" );
        try
        {
            instance.doModifyDefaultAdminUserPassword( request );
            fail( "Shoulf have thrown" );
        }
        catch( AccessDeniedException e )
        {
            List<IPassword> history = AdminUserHome.selectUserPasswordHistory( user.getUserId( ) );
            assertEquals( 0, history.size( ) );
            LuteceDefaultAdminUser stored = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertTrue( stored.getPassword( ).check( password ) );
        }
    }
    @Test
    public void testDoModifyDefaultAdminUserPasswordNoToken( ) throws AccessDeniedException
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );
        String password = "Pa55word!";

        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( password ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
        
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", user );
        request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", user );
        request.addParameter( Parameters.PASSWORD_CURRENT, password );
        request.addParameter( Parameters.NEW_PASSWORD, password + "_mod" );
        request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, password + "_mod" );

        try
        {
            instance.doModifyDefaultAdminUserPassword( request );
            fail( "Shoulf have thrown" );
        }
        catch( AccessDeniedException e )
        {
            List<IPassword> history = AdminUserHome.selectUserPasswordHistory( user.getUserId( ) );
            assertEquals( 0, history.size( ) );
            LuteceDefaultAdminUser stored = adminUserDAO.loadDefaultAdminUser( user.getUserId( ) );
            assertTrue( stored.getPassword( ).check( password ) );
        }
    }
    @Test
    public void testDoModifyAccessibilityMode( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AccessibilityModeAdminUserMenuItemProvider.TEMPLATE ) );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        boolean bAccessibilityMode = _user.getAccessibilityMode( );
        try
        {
            
            instance.doModifyAccessibilityMode( request );
            assertEquals( !bAccessibilityMode, _user.getAccessibilityMode( ) );
        }
        finally
        {
            _user.setAccessibilityMode( bAccessibilityMode );
            AdminUserHome.update( _user );
        }
    }
    @Test
    public void testDoModifyAccessibilityModeInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, AccessibilityModeAdminUserMenuItemProvider.TEMPLATE ) + "b" );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        boolean bAccessibilityMode = _user.getAccessibilityMode( );
        try
        {
            
            instance.doModifyAccessibilityMode( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( bAccessibilityMode, _user.getAccessibilityMode( ) );
        }
        finally
        {
            _user.setAccessibilityMode( bAccessibilityMode );
            AdminUserHome.update( _user );
        }
    }
    @Test
    public void testDoModifyAccessibilityModeNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        getUser( request );
        AdminUserUtils.registerAdminUser( request, _user );
        boolean bAccessibilityMode = _user.getAccessibilityMode( );
        try
        {
            
            instance.doModifyAccessibilityMode( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( bAccessibilityMode, _user.getAccessibilityMode( ) );
        }
        finally
        {
            _user.setAccessibilityMode( bAccessibilityMode );
            AdminUserHome.update( _user );
        }
    }

    /**
     * A user nobody else has, with the rights given: its shortcuts are its own
     */
    private AdminUser getShortcutUser( MockHttpServletRequest request, String... strRights )
    {
        AdminUser user = new AdminUser( );
        user.setUserId( 900000 + new SecureRandom( ).nextInt( 99999 ) );
        user.setAccessCode( "junit-shortcuts" );
        user.setLocale( Locale.FRENCH );

        Map<String, Right> mapRights = new HashMap<>( );

        for ( String strRight : strRights )
        {
            mapRights.put( strRight, RightHome.findByPrimaryKey( strRight ) );
        }

        user.setRights( mapRights );
        AdminUserUtils.registerAdminUser( request, user );

        return user;
    }

    private MockHttpServletRequest getShortcutsRequest( String strAction, String... strShortcuts )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "shortcut_action", strAction );

        if ( strShortcuts.length > 0 )
        {
            request.setParameter( "shortcut", strShortcuts );
        }

        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/user/admin_home.html" ) );

        return request;
    }

    @Test
    public void testDoModifyHomeShortcutsSaveAndReset( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = getShortcutsRequest( "save", "CORE_USERS_MANAGEMENT", "CORE_ADMIN_SITE", "CORE_CACHE_MANAGEMENT" );
        AdminUser user = getShortcutUser( request, "CORE_ADMIN_SITE", "CORE_USERS_MANAGEMENT" );
        String strUserId = Integer.toString( user.getUserId( ) );

        try
        {
            instance.doModifyHomeShortcuts( request );
            assertEquals( "CORE_USERS_MANAGEMENT,CORE_ADMIN_SITE", AdminUserPreferencesService.instance( ).get( strUserId, "core.home.shortcuts", null ),
                    "the order is kept, a right the user lacks is dropped" );

            request = getShortcutsRequest( "reset" );
            AdminUserUtils.registerAdminUser( request, user );
            instance.doModifyHomeShortcuts( request );
            assertFalse( AdminUserPreferencesService.instance( ).existsKey( strUserId, "core.home.shortcuts" ) );
        }
        finally
        {
            AdminUserPreferencesService.instance( ).clearKey( strUserId, "core.home.shortcuts" );
        }
    }

    @Test
    public void testDoModifyHomeShortcutsDefault( ) throws AccessDeniedException
    {
        String strDefaultBefore = DatastoreService.getDataValue( "core.home.shortcuts.default", null );

        // Without the right to manage the home page, the default list may not be set
        MockHttpServletRequest request = getShortcutsRequest( "default", "CORE_USERS_MANAGEMENT" );
        getShortcutUser( request, "CORE_ADMIN_SITE", "CORE_USERS_MANAGEMENT" );

        try
        {
            instance.doModifyHomeShortcuts( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( strDefaultBefore, DatastoreService.getDataValue( "core.home.shortcuts.default", null ) );
        }

        request = getShortcutsRequest( "default", "CORE_USERS_MANAGEMENT" );
        getShortcutUser( request, "CORE_ADMIN_SITE", "CORE_USERS_MANAGEMENT", "CORE_DASHBOARD_MANAGEMENT" );

        try
        {
            instance.doModifyHomeShortcuts( request );
            assertEquals( "CORE_USERS_MANAGEMENT", DatastoreService.getDataValue( "core.home.shortcuts.default", null ) );
        }
        finally
        {
            if ( strDefaultBefore != null )
            {
                DatastoreService.setDataValue( "core.home.shortcuts.default", strDefaultBefore );
            }
            else
            {
                DatastoreService.removeData( "core.home.shortcuts.default" );
            }
        }
    }

    @Test
    public void testDoModifyHomeShortcutsUserDisabled( )
    {
        String strEnabledBefore = DatastoreService.getDataValue( "portal.site.site_property.bo.shortcuts.checkbox", null );
        MockHttpServletRequest request = getShortcutsRequest( "save", "CORE_USERS_MANAGEMENT" );
        AdminUser user = getShortcutUser( request, "CORE_ADMIN_SITE", "CORE_USERS_MANAGEMENT" );

        try
        {
            DatastoreService.setDataValue( "portal.site.site_property.bo.shortcuts.checkbox", "0" );
            instance.doModifyHomeShortcuts( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserPreferencesService.instance( ).existsKey( Integer.toString( user.getUserId( ) ), "core.home.shortcuts" ) );
        }
        finally
        {
            if ( strEnabledBefore != null )
            {
                DatastoreService.setDataValue( "portal.site.site_property.bo.shortcuts.checkbox", strEnabledBefore );
            }
            else
            {
                DatastoreService.removeData( "portal.site.site_property.bo.shortcuts.checkbox" );
            }
        }
    }

    @Test
    public void testDoModifyHomeShortcutsInvalidToken( )
    {
        MockHttpServletRequest request = getShortcutsRequest( "save", "CORE_USERS_MANAGEMENT" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, "invalid" );
        AdminUser user = getShortcutUser( request, "CORE_ADMIN_SITE", "CORE_USERS_MANAGEMENT" );

        try
        {
            instance.doModifyHomeShortcuts( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminUserPreferencesService.instance( ).existsKey( Integer.toString( user.getUserId( ) ), "core.home.shortcuts" ) );
        }
    }

    /**
     * The header writes the name of the user, escaped, not the content of the last dashboard zone
     */
    @Test
    public void testHeaderWritesTheUserName( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = new AdminUser( );
        user.setFirstName( "Bh\"<div class=\"card\">" );
        user.setLastName( "Header" );
        AdminUserUtils.registerAdminUser( request, user );

        String strHeader = instance.getAdminMenuHeader( request ).toString( );

        assertTrue( strHeader.contains( "data-username=\"Bh&quot;&lt;div class=&quot;card&quot;&gt; Header\"" ), strHeader );
        assertFalse( strHeader.contains( "Bh\"<div class=\"card\">" ), strHeader );
    }

    /**
     * A dashboard moved to the last zone (announced as not displayed) is not written in the header
     */
    @Test
    public void testDashboardOfTheLastZoneNotInTheHeader( ) throws AccessDeniedException
    {
        IDashboardComponent dashboard = DashboardHome.findByPrimaryKey( "CORE_PAGES" );
        int nZone = dashboard.getZone( );
        int nOrder = dashboard.getOrder( );

        try
        {
            dashboard.setZone( 4 );
            dashboard.setOrder( 2 );
            DashboardHome.update( dashboard );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUser user = new AdminUser( );
            user.setFirstName( "Bh" );
            user.setLastName( "Zone" );
            AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_ADMIN_SITE" );

            String strHeader = instance.getAdminMenuHeader( request );

            assertTrue( strHeader.contains( "data-username=\"Bh Zone\"" ), strHeader );
            assertFalse( strHeader.contains( "site_page_dashboard" ), strHeader );
        }
        finally
        {
            dashboard.setZone( nZone );
            dashboard.setOrder( nOrder );
            DashboardHome.update( dashboard );
        }
    }

    /**
     * The password change of the default module is a public URL (reached before the forced change is done): without a signed in
     * administrator it leads to the login page instead of failing
     */
    @Test
    public void testDoModifyDefaultAdminUserPasswordWithoutUser( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PASSWORD_CURRENT, "Pa55word!" );
        request.addParameter( Parameters.NEW_PASSWORD, "Pa55word!_mod" );
        request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, "Pa55word!_mod" );

        String strUrl = instance.doModifyDefaultAdminUserPassword( request );

        assertEquals( AppPathService.getAbsoluteUrl( request, AdminAuthenticationService.getInstance( ).getLoginPageUrl( ) ), strUrl );
        assertTrue( strUrl.startsWith( "http" ), "absolute URL: the JSP is under jsp/admin/user/ " + strUrl );
    }

    private LuteceDefaultAdminUser insertPasswordUser( String strPassword )
    {
        String randomUsername = "user" + new SecureRandom( ).nextLong( );
        LuteceDefaultAdminUser user = new LuteceDefaultAdminUser( randomUsername, new LuteceDefaultAdminAuthentication( ) );
        user.setPassword( passwordFactory.getPasswordFromCleartext( strPassword ) );
        user.setFirstName( randomUsername );
        user.setLastName( randomUsername );
        user.setEmail( randomUsername + "@lutece.fr" );
        adminUserDAO.insert( user );
        return user;
    }

    private MockHttpServletRequest passwordRequest( LuteceDefaultAdminUser user, String strCurrent, boolean bToken )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.getSession( true ).setAttribute( "lutece_admin_user", user );
        request.setRemoteAddr( "10.1." + new SecureRandom( ).nextInt( 250 ) + ".9" );
        request.addParameter( Parameters.PASSWORD_CURRENT, strCurrent );
        request.addParameter( Parameters.NEW_PASSWORD, "Pa55word!_new" );
        request.addParameter( Parameters.CONFIRM_NEW_PASSWORD, "Pa55word!_new" );
        if ( bToken )
        {
            request.addParameter( "token", _securityTokenService.getToken( request, TEMPLATE_PASSWORD ) );
        }
        return request;
    }

    /**
     * The security token is checked before the current password: without it, a right and a wrong current password get the same refusal
     */
    @Test
    public void testDoModifyDefaultAdminUserPasswordChecksTheTokenFirst( )
    {
        LuteceDefaultAdminUser user = insertPasswordUser( "Pa55word!" );
        try
        {
            assertThrows( AccessDeniedException.class, ( ) -> instance.doModifyDefaultAdminUserPassword( passwordRequest( user, "BOGUS", false ) ) );
            assertThrows( AccessDeniedException.class, ( ) -> instance.doModifyDefaultAdminUserPassword( passwordRequest( user, "Pa55word!", false ) ) );
        }
        finally
        {
            adminUserDAO.delete( user.getUserId( ) );
        }
    }

    /**
     * A wrong current password counts as a login failure of the account: once the maximum is reached, the session is signed out
     */
    @Test
    public void testWrongCurrentPasswordCountsAsALoginFailure( ) throws AccessDeniedException
    {
        String strMax = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        String strInterval = AdminUserService.getSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );
        LuteceDefaultAdminUser user = insertPasswordUser( "Pa55word!" );
        try
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, "3" );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, "10" );
            for ( int i = 0; i < 2; i++ )
            {
                MockHttpServletRequest request = passwordRequest( user, "BOGUS", true );
                instance.doModifyDefaultAdminUserPassword( request );
                assertNotNull( AdminUserService.getAdminUser( request ), "still signed in after failure " + ( i + 1 ) );
            }
            MockHttpServletRequest request = passwordRequest( user, "BOGUS", true );

            String strUrl = instance.doModifyDefaultAdminUserPassword( request );

            assertNull( AdminUserService.getAdminUser( request ), "signed out after 3 failures" );
            assertTrue( strUrl.contains( "AdminMessage.jsp" ), strUrl );
            UserLog userLog = new UserLog( );
            userLog.setAccessCode( user.getAccessCode( ) );
            assertEquals( 3, UserLogHome.getLoginErrorsByAccessCode( userLog, 10 ), "failures logged for the account" );
        }
        finally
        {
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX, strMax );
            AdminUserService.updateSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL, strInterval );
            adminUserDAO.delete( user.getUserId( ) );
        }
    }
}
