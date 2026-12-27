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
package fr.paris.lutece.portal.web.rbac;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Collection;
import java.util.List;
import java.util.Random;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.rbac.RBACRoleHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.util.password.IPasswordFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

/**
 * StyleSheetJspBean Test Class
 *
 */
public class RoleManagementJspBeanTest extends LuteceTestCase
{
    private @Inject IPasswordFactory _passwordFactory;
    private AdminUser _administrator;
    private @Inject ISecurityTokenService _securityTokenService;
    private @Inject RoleManagementJspBean bean;

    @BeforeEach
    public void setUpAdministrator( )
    {
        // an administrator of the test, so that the "admin" account of the initial data is never used
        _administrator = AdminUserTestUtils.createAdministrator( _passwordFactory );
    }

    @AfterEach
    public void removeAdministrator( )
    {
        AdminUserTestUtils.removeUser( _administrator );
    }

    /**
     * Test of getManageRoles method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     */
    @Test
    public void testGetManageRoles( ) throws AccessDeniedException
    {
        System.out.println( "getManageRoles" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RoleManagementJspBean.RIGHT_MANAGE_ROLES );

        bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
        assertTrue( StringUtils.isNotEmpty( bean.getManageRoles( request ) ) );
    }

    /**
     * Test of getCreateRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     */
    @Test
    public void testGetCreateRole( ) throws AccessDeniedException
    {
        System.out.println( "getCreateRole" );

        MockHttpServletRequest request = new MockHttpServletRequest( );

        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RoleManagementJspBean.RIGHT_MANAGE_ROLES );

        bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
        assertTrue( StringUtils.isNotEmpty( bean.getCreateRole( request ) ) );
    }

    /**
     * Test of doCreateRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoCreateRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        final String roleName = getRandomName( );
        request.setParameter( "role_key", roleName );
        request.setParameter( "role_description", roleName );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/rbac/create_role.html" ) );
        try
        {
            assertFalse( RBACRoleHome.checkExistRole( roleName ) );
            bean.doCreateRole( request );
            assertTrue( RBACRoleHome.checkExistRole( roleName ) );
        }
        finally
        {
            RBACRoleHome.remove( roleName );
        }
    }

    @Test
    public void testDoCreateRoleInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        final String roleName = getRandomName( );
        request.setParameter( "role_key", roleName );
        request.setParameter( "role_description", roleName );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/rbac/create_role.html" ) + "b" );
        try
        {
            assertFalse( RBACRoleHome.checkExistRole( roleName ) );
            bean.doCreateRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( RBACRoleHome.checkExistRole( roleName ) );
        }
        finally
        {
            RBACRoleHome.remove( roleName );
        }
    }

    @Test
    public void testDoCreateRoleNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        final String roleName = getRandomName( );
        request.setParameter( "role_key", roleName );
        request.setParameter( "role_description", roleName );
        try
        {
            assertFalse( RBACRoleHome.checkExistRole( roleName ) );
            bean.doCreateRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( RBACRoleHome.checkExistRole( roleName ) );
        }
        finally
        {
            RBACRoleHome.remove( roleName );
        }
    }

    /**
     * Test of doModifyRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoModifyRole( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "role_key_previous", role.getKey( ) );
        request.setParameter( "role_description", role.getKey( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/rbac/view_role_description.html" ) );
        try
        {
            RBACRole stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ), stored.getDescription( ) );
            bean.doModifyRole( request );
            stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ) + "_mod", stored.getDescription( ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoModifyRoleInvalidToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "role_key_previous", role.getKey( ) );
        request.setParameter( "role_description", role.getKey( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/rbac/view_role_description.html" ) + "b" );
        try
        {
            RBACRole stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ), stored.getDescription( ) );
            bean.doModifyRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            RBACRole stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ), stored.getDescription( ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoModifyRoleNoToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "role_key_previous", role.getKey( ) );
        request.setParameter( "role_description", role.getKey( ) + "_mod" );
        try
        {
            RBACRole stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ), stored.getDescription( ) );
            bean.doModifyRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            RBACRole stored = RBACRoleHome.findByPrimaryKey( role.getKey( ) );
            assertEquals( role.getDescription( ), stored.getDescription( ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    /**
     * Test of doConfirmRemoveRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     */
    @Test
    public void testDoConfirmRemoveRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", "role" );
        bean.doConfirmRemoveRole( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
    }

    /**
     * Test of doRemoveRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoRemoveRole( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/rbac/DoRemoveRole.jsp" ) );
        try
        {
            assertTrue( RBACRoleHome.checkExistRole( role.getKey( ) ) );
            bean.doRemoveRole( request );
            assertFalse( RBACRoleHome.checkExistRole( role.getKey( ) ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoRemoveRoleInvalidToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/rbac/DoRemoveRole.jsp" ) + "b" );
        try
        {
            assertTrue( RBACRoleHome.checkExistRole( role.getKey( ) ) );
            bean.doRemoveRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( RBACRoleHome.checkExistRole( role.getKey( ) ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoRemoveRoleNoToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        try
        {
            assertTrue( RBACRoleHome.checkExistRole( role.getKey( ) ) );
            bean.doRemoveRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( RBACRoleHome.checkExistRole( role.getKey( ) ) );
        }
        finally
        {
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoConfirmRemoveControlFromRole( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "rbac_id", "1" );
        bean.doConfirmRemoveControlFromRole( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
    }

    /**
     * Test of doRemoveControlFromRole method, of class fr.paris.lutece.portal.web.rbac.RoleManagementJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoRemoveControlFromRole( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        RBAC rBAC = new RBAC( );
        rBAC.setRoleKey( role.getKey( ) );
        rBAC.setResourceId( "*" );
        rBAC.setPermissionKey( "*" );
        rBAC.setResourceTypeKey( "*" );
        RBACHome.create( rBAC );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "rbac_id", Integer.toString( rBAC.getRBACId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/rbac/DoRemoveControlFromRole.jsp" ) );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            boolean found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertTrue( found );
            bean.doRemoveControlFromRole( request );
            rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertFalse( found );
        }
        finally
        {
            RBACHome.remove( rBAC.getRBACId( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoRemoveControlFromRoleInvalidToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        RBAC rBAC = new RBAC( );
        rBAC.setRoleKey( role.getKey( ) );
        rBAC.setResourceId( "*" );
        rBAC.setPermissionKey( "*" );
        rBAC.setResourceTypeKey( "*" );
        RBACHome.create( rBAC );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "rbac_id", Integer.toString( rBAC.getRBACId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/rbac/DoRemoveControlFromRole.jsp" ) + "b" );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            boolean found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertTrue( found );
            bean.doRemoveControlFromRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            boolean found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertTrue( found );
        }
        finally
        {
            RBACHome.remove( rBAC.getRBACId( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoRemoveControlFromRoleNoToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        RBAC rBAC = new RBAC( );
        rBAC.setRoleKey( role.getKey( ) );
        rBAC.setResourceId( "*" );
        rBAC.setPermissionKey( "*" );
        rBAC.setResourceTypeKey( "*" );
        RBACHome.create( rBAC );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "rbac_id", Integer.toString( rBAC.getRBACId( ) ) );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            boolean found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertTrue( found );
            bean.doRemoveControlFromRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            boolean found = false;
            for ( RBAC aRBAC : rbacs )
            {
                if ( aRBAC.getRBACId( ) == rBAC.getRBACId( ) )
                {
                    found = true;
                    break;
                }
            }
            assertTrue( found );
        }
        finally
        {
            RBACHome.remove( rBAC.getRBACId( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoAssignUsers( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the bean is session scoped: initialize it in this test, never rely on a previous test
        AdminUserUtils.registerAdminUser( request, _administrator );
        bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) );
        Collection<AdminUser> users = AdminUserHome.findUserList( );
        for ( AdminUser user : users )
        {
            request.addParameter( "available_users_list", Integer.toString( user.getUserId( ) ) );
        }
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        request.setParameter( "role_key", role.getKey( ) );
        try
        {
            bean.doAssignUsers( request );
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
            }
        }
        finally
        {
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                AdminUserHome.removeRoleForUser( user.getUserId( ), role.getKey( ) );
            }
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    /**
     * A manager of level 2 can neither give nor withdraw a role to a user of level 0 (the screen does not offer it)
     */
    @Test
    public void testDoAssignUsersRefusesAHigherUser( ) throws AccessDeniedException
    {
        AdminUser target = AdminUserHome.findUserList( ).stream( ).filter( u -> u.getUserLevel( ) == 0 ).findFirst( ).orElseThrow( );
        AdminUser manager = new AdminUser( );
        manager.setUserLevel( 2 );
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( request, manager, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            RoleManagementJspBean managerBean = new RoleManagementJspBean( );
            managerBean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) );
            request.setParameter( "role_key", role.getKey( ) );
            request.addParameter( "available_users_list", Integer.toString( target.getUserId( ) ) );
            assertThrows( AccessDeniedException.class, ( ) -> managerBean.doAssignUsers( request ) );
            assertFalse( AdminUserHome.hasRole( target, role.getKey( ) ), "role not given" );

            AdminUserHome.createRoleForUser( target.getUserId( ), role.getKey( ) );
            MockHttpServletRequest unassign = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( unassign, manager, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            managerBean.init( unassign, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            unassign.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( unassign, "AssignUsersRole.jsp" ) );
            unassign.setParameter( "role_key", role.getKey( ) );
            unassign.setParameter( "id_user", Integer.toString( target.getUserId( ) ) );
            unassign.setParameter( "anchor", "x" );
            managerBean.doUnAssignUser( unassign );
            assertTrue( AdminUserHome.hasRole( target, role.getKey( ) ), "role not withdrawn" );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( target.getUserId( ), role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoAssignUsersInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) + "b" );
        Collection<AdminUser> users = AdminUserHome.findUserList( );
        for ( AdminUser user : users )
        {
            request.addParameter( "available_users_list", Integer.toString( user.getUserId( ) ) );
        }
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        request.setParameter( "role_key", role.getKey( ) );
        try
        {
            bean.doAssignUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                assertFalse( AdminUserHome.hasRole( user, role.getKey( ) ) );
            }
        }
        finally
        {
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                AdminUserHome.removeRoleForUser( user.getUserId( ), role.getKey( ) );
            }
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoAssignUsersNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Collection<AdminUser> users = AdminUserHome.findUserList( );
        for ( AdminUser user : users )
        {
            request.addParameter( "available_users_list", Integer.toString( user.getUserId( ) ) );
        }
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        request.setParameter( "role_key", role.getKey( ) );
        try
        {
            bean.doAssignUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                assertFalse( AdminUserHome.hasRole( user, role.getKey( ) ) );
            }
        }
        finally
        {
            users = AdminUserHome.findUserList( );
            for ( AdminUser user : users )
            {
                AdminUserHome.removeRoleForUser( user.getUserId( ), role.getKey( ) );
            }
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoSelectPermissions( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "select_resources", "all" );
        request.setParameter( "select_permissions", "all" );
        request.setParameter( "resource_type", Page.RESOURCE_TYPE );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/rbac/select_permissions.html" ) );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertTrue( rbacs.isEmpty( ) );
            bean.doSelectPermissions( request );
            rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertEquals( 1, rbacs.size( ) );
            RBAC rbac = rbacs.iterator( ).next( );
            assertEquals( Page.RESOURCE_TYPE, rbac.getResourceTypeKey( ) );
            assertEquals( RBAC.WILDCARD_RESOURCES_ID, rbac.getResourceId( ) );
            assertEquals( RBAC.WILDCARD_PERMISSIONS_KEY, rbac.getPermissionKey( ) );
        }
        finally
        {
            RBACHome.removeForRoleKey( role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoSelectPermissionsInvalidToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "select_resources", "all" );
        request.setParameter( "select_permissions", "all" );
        request.setParameter( "resource_type", Page.RESOURCE_TYPE );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/rbac/select_permissions.html" ) + "b" );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertTrue( rbacs.isEmpty( ) );
            bean.doSelectPermissions( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertTrue( rbacs.isEmpty( ) );
        }
        finally
        {
            RBACHome.removeForRoleKey( role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoSelectPermissionsNoToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "select_resources", "all" );
        request.setParameter( "select_permissions", "all" );
        request.setParameter( "resource_type", Page.RESOURCE_TYPE );
        try
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertTrue( rbacs.isEmpty( ) );
            bean.doSelectPermissions( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Collection<RBAC> rbacs = RBACHome.findResourcesByCode( role.getKey( ) );
            assertTrue( rbacs.isEmpty( ) );
        }
        finally
        {
            RBACHome.removeForRoleKey( role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoUnAssignUser( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        AdminUser user = _administrator;
        int userId = user.getUserId( );
        AdminUserHome.createRoleForUser( userId, role.getKey( ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // the bean is session scoped: initialize it in this test, never rely on a previous test
        AdminUserUtils.registerAdminUser( request, _administrator );
        bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "id_user", Integer.toString( userId ) );
        request.setParameter( "anchor", "anchor" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) );
        try
        {
            assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
            bean.doUnAssignUser( request );
            assertFalse( AdminUserHome.hasRole( user, role.getKey( ) ) );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( userId, role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    /**
     * The role given to a user and withdrawn from the user are written in the access log, once each; nothing is written when the action is refused
     * or changes nothing
     */
    @Test
    public void testAssignmentsAreWrittenInTheAccessLog( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        int nIdUser = _administrator.getUserId( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUser( request, _administrator );
        bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "available_users_list", Integer.toString( nIdUser ) );
        request.setParameter( "id_user", Integer.toString( nIdUser ) );
        try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            assertThrows( AccessDeniedException.class, ( ) -> bean.doAssignUsers( request ) );
            assertEquals( List.of( ), capture.messages( Level.INFO ) );

            for ( int i = 0; i < 2; i++ )
            {
                request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) );
                bean.doAssignUsers( request );
            }
            for ( int i = 0; i < 2; i++ )
            {
                request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) );
                bean.doUnAssignUser( request );
            }

            String strData = "{\"id_user\":" + nIdUser + ",\"role\":\"" + role.getKey( ) + "\"}";
            List<String> listMessages = capture.messages( Level.INFO );
            assertEquals( 2, listMessages.size( ) );
            assertTrue( listMessages.get( 0 ).contains( "|RIGHTS|lutece.admin.assignAdminRole|" ) && listMessages.get( 0 ).contains( strData ) );
            assertTrue( listMessages.get( 1 ).contains( "|RIGHTS|lutece.admin.unassignAdminRole|" ) && listMessages.get( 1 ).contains( strData ) );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( nIdUser, role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoUnAssignUserInvalidToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        AdminUser user = _administrator;
        int userId = user.getUserId( );
        AdminUserHome.createRoleForUser( userId, role.getKey( ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "id_user", Integer.toString( userId ) );
        request.setParameter( "anchor", "anchor" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "AssignUsersRole.jsp" ) + "b" );
        try
        {
            assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
            bean.doUnAssignUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( userId, role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    @Test
    public void testDoUnAssignUserNoToken( ) throws AccessDeniedException
    {
        RBACRole role = new RBACRole( );
        role.setKey( getRandomName( ) );
        role.setDescription( role.getKey( ) );
        RBACRoleHome.create( role );
        AdminUser user = _administrator;
        int userId = user.getUserId( );
        AdminUserHome.createRoleForUser( userId, role.getKey( ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "role_key", role.getKey( ) );
        request.setParameter( "id_user", Integer.toString( userId ) );
        request.setParameter( "anchor", "anchor" );
        try
        {
            assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
            bean.doUnAssignUser( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminUserHome.hasRole( user, role.getKey( ) ) );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( userId, role.getKey( ) );
            RBACRoleHome.remove( role.getKey( ) );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }

    /**
     * The error message of the creation of a role leads back to the creation form when there is no page to go back to
     */
    @Test
    public void testDoCreateRoleMissingFieldReturnsToTheCreationScreen( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.doCreateRole( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/rbac/CreateRole.jsp" ), message.getBackUrl( ) );
    }

    /**
     * The screens of the addition of a control to a role, opened without a resource type or with a resource type that does
     * not exist, show the roles list instead of failing
     */
    @Test
    public void testSelectionScreensWithoutOrUnknownResourceType( ) throws AccessDeniedException
    {
        for ( String strResourceType : new String [ ] {
                null, "UNKNOWN_RESOURCE_TYPE"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            request.addParameter( "role_key", "all_site_manager" );
            request.addParameter( "select_resources", "all" );
            if ( strResourceType != null )
            {
                request.addParameter( "resource_type", strResourceType );
            }
            bean.init( request, RoleManagementJspBean.RIGHT_MANAGE_ROLES );
            String strManagePage = bean.getManageRoles( request );

            assertEquals( strManagePage, bean.getAddControlToRole( request ), "getAddControlToRole " + strResourceType );
            assertEquals( strManagePage, bean.getSelectSpecificIds( request ), "getSelectSpecificIds " + strResourceType );
            assertEquals( strManagePage, bean.getSelectPermissions( request ), "getSelectPermissions " + strResourceType );
        }
    }
}
