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
package fr.paris.lutece.portal.web.mailinglist;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.mailinglist.MailingList;
import fr.paris.lutece.portal.business.mailinglist.MailingListFilter;
import fr.paris.lutece.portal.business.mailinglist.MailingListHome;
import fr.paris.lutece.portal.business.mailinglist.MailingListUsersFilter;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroup;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.mailinglist.AdminMailingListService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.util.password.IPasswordFactory;

public class MailingListJspBeanTest extends LuteceTestCase
{
    private @Inject IPasswordFactory _passwordFactory;
    private AdminUser _administrator;
    private MailingList mailingList;
    private @Inject MailingListJspBean bean;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        // an administrator of the test, so that the "admin" account of the initial data is never used
        _administrator = AdminUserTestUtils.createAdministrator( _passwordFactory );
        mailingList = new MailingList( );
        mailingList.setName( getRandomName( ) );
        mailingList.setDescription( mailingList.getName( ) );
        mailingList.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        MailingListHome.create( mailingList );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        MailingList storedMailinglist = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
        if ( storedMailinglist != null )
        {
            for ( MailingListUsersFilter filter : storedMailinglist.getFilters( ) )
            {
                MailingListHome.deleteFilterToMailingList( filter, mailingList.getId( ) );
            }
            MailingListHome.remove( mailingList.getId( ) );
        }
        AdminUserTestUtils.removeUser( _administrator );
    }

    private void login( MockHttpServletRequest request ) throws AccessDeniedException
    {
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), MailingListJspBean.RIGHT_MANAGE_MAILINGLISTS );
        bean.init( request, MailingListJspBean.RIGHT_MANAGE_MAILINGLISTS );
    }

    private MailingList createMailingListOfOtherWorkgroup( )
    {
        MailingList other = new MailingList( );
        other.setName( getRandomName( ) );
        other.setDescription( other.getName( ) );
        other.setWorkgroup( getRandomName( ) );
        MailingListHome.create( other );
        return other;
    }

    @Test
    public void testDoModifyMailingListOtherWorkgroup( ) throws AccessDeniedException
    {
        MailingList other = createMailingListOfOtherWorkgroup( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            login( request );
            request.setParameter( "id_mailinglist", Integer.toString( other.getId( ) ) );
            request.setParameter( "name", other.getName( ) + "_mod" );
            request.setParameter( "description", other.getDescription( ) );
            request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/mailinglist/modify_mailinglist.html" ) );

            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyMailingList( request ) );
            MailingList stored = MailingListHome.findByPrimaryKey( other.getId( ) );
            assertEquals( other.getName( ), stored.getName( ) );
            assertEquals( other.getWorkgroup( ), stored.getWorkgroup( ) );
        }
        finally
        {
            MailingListHome.remove( other.getId( ) );
        }
    }

    @Test
    public void testGetViewUsersOtherWorkgroup( ) throws AccessDeniedException
    {
        AdminWorkgroup workgroup = new AdminWorkgroup( );
        workgroup.setKey( getRandomName( ) );
        workgroup.setDescription( workgroup.getKey( ) );
        AdminWorkgroupHome.create( workgroup );
        AdminUser admin = _administrator;
        AdminWorkgroupHome.addUserForWorkgroup( admin, workgroup.getKey( ) );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            login( request );
            request.setParameter( "workgroup", workgroup.getKey( ) );
            request.setParameter( "role", AdminMailingListService.ALL_ROLES );

            String strHtml = bean.getViewUsers( request );

            assertFalse( strHtml.contains( admin.getEmail( ) ) );
        }
        finally
        {
            AdminWorkgroupHome.removeAllUsersForWorkgroup( workgroup.getKey( ) );
            AdminWorkgroupHome.remove( workgroup.getKey( ) );
        }
    }

    @Test
    public void testGetUserMailingListsWideSearch( ) throws AccessDeniedException
    {
        MailingList other = createMailingListOfOtherWorkgroup( );
        try
        {
            MailingListFilter filter = new MailingListFilter( );
            filter.setName( other.getName( ) );
            filter.setWideSearch( true );

            assertTrue( AdminMailingListService.getUserMailingListsByFilter( new AdminUser( ), filter ).stream( )
                    .noneMatch( list -> list.getId( ) == other.getId( ) ) );
        }
        finally
        {
            MailingListHome.remove( other.getId( ) );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }
    @Test
    public void testDoAddUsers( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/add_users.html" ) );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        assertFalse( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );

        bean.doAddUsers( request );

        assertTrue( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );
    }
    @Test
    public void testDoAddUsersInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/add_users.html" ) + "b" );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        assertFalse( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );
        try
        {
            bean.doAddUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );
        }
    }
    @Test
    public void testDoAddUsersNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        assertFalse( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );
        try
        {
            bean.doAddUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( MailingListHome.checkFilter( filter, mailingList.getId( ) ) );
        }
    }
    @Test
    public void testDoCreateMailingList( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        final String name = getRandomName( );
        request.setParameter( "name", name );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "description", name );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/create_mailinglist.html" ) );

        MailingListHome.findAll( ).forEach( mailingList -> {
            assertFalse( name.equals( mailingList.getName( ) ) );
        } );
        try
        {
            bean.doCreateMailingList( request );
            assertEquals( 1, MailingListHome.findAll( ).stream( ).filter( mailingList -> {
                return name.equals( mailingList.getName( ) );
            } ).count( ) );
        }
        finally
        {
            MailingListHome.findAll( ).stream( ).filter( mailingList -> {
                return name.equals( mailingList.getName( ) );
            } ).forEach( mailingList -> {
                MailingListHome.remove( mailingList.getId( ) );
            } );
        }
    }
    @Test
    public void testDoCreateMailingListInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        final String name = getRandomName( );
        request.setParameter( "name", name );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "description", name );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/create_mailinglist.html" ) + "b" );

        MailingListHome.findAll( ).forEach( mailingList -> {
            assertFalse( name.equals( mailingList.getName( ) ) );
        } );
        try
        {
            bean.doCreateMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            MailingListHome.findAll( ).forEach( mailingList -> {
                assertFalse( name.equals( mailingList.getName( ) ) );
            } );
        }
        finally
        {
            MailingListHome.findAll( ).stream( ).filter( mailingList -> {
                return name.equals( mailingList.getName( ) );
            } ).forEach( mailingList -> {
                MailingListHome.remove( mailingList.getId( ) );
            } );
        }
    }
    @Test
    public void testDoCreateMailingListNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        final String name = getRandomName( );
        request.setParameter( "name", name );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( "description", name );

        MailingListHome.findAll( ).forEach( mailingList -> {
            assertFalse( name.equals( mailingList.getName( ) ) );
        } );
        try
        {
            bean.doCreateMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            MailingListHome.findAll( ).forEach( mailingList -> {
                assertFalse( name.equals( mailingList.getName( ) ) );
            } );
        }
        finally
        {
            MailingListHome.findAll( ).stream( ).filter( mailingList -> {
                return name.equals( mailingList.getName( ) );
            } ).forEach( mailingList -> {
                MailingListHome.remove( mailingList.getId( ) );
            } );
        }
    }
    @Test
    public void testDoDeleteFilter( ) throws AccessDeniedException
    {
        assertEquals( 0, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        MailingListHome.addFilterToMailingList( filter, mailingList.getId( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/modify_mailinglist.html" ) );

        assertEquals( 1, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
        bean.doDeleteFilter( request );
        assertEquals( 0, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
    }
    @Test
    public void testDoDeleteFilterInvalidToken( ) throws AccessDeniedException
    {
        assertEquals( 0, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        MailingListHome.addFilterToMailingList( filter, mailingList.getId( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/modify_mailinglist.html" ) + "b" );

        assertEquals( 1, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
        try
        {
            bean.doDeleteFilter( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( 1, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
        }
    }
    @Test
    public void testDoDeleteFilterNoToken( ) throws AccessDeniedException
    {
        assertEquals( 0, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );

        MailingListUsersFilter filter = new MailingListUsersFilter( );
        filter.setRole( AdminMailingListService.ALL_ROLES );
        filter.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        MailingListHome.addFilterToMailingList( filter, mailingList.getId( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "role", AdminMailingListService.ALL_ROLES );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );

        assertEquals( 1, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
        try
        {
            bean.doDeleteFilter( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( 1, MailingListHome.findByPrimaryKey( mailingList.getId( ) ).getFilters( ).size( ) );
        }
    }
    @Test
    public void testDoModifyMailingList( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "name", mailingList.getName( ) + "_mod" );
        request.setParameter( "description", mailingList.getDescription( ) + "_mod" );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/modify_mailinglist.html" ) );

        MailingList storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
        assertEquals( mailingList.getName( ), storedMailling.getName( ) );
        assertEquals( mailingList.getDescription( ), storedMailling.getDescription( ) );

        bean.doModifyMailingList( request );

        storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
        assertEquals( mailingList.getName( ) + "_mod", storedMailling.getName( ) );
        assertEquals( mailingList.getDescription( ) + "_mod", storedMailling.getDescription( ) );
    }
    @Test
    public void testDoModifyMailingListInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "name", mailingList.getName( ) + "_mod" );
        request.setParameter( "description", mailingList.getDescription( ) + "_mod" );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/mailinglist/modify_mailinglist.html" ) + "b" );

        MailingList storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
        assertEquals( mailingList.getName( ), storedMailling.getName( ) );
        assertEquals( mailingList.getDescription( ), storedMailling.getDescription( ) );
        try
        {
            bean.doModifyMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
            assertEquals( mailingList.getName( ), storedMailling.getName( ) );
            assertEquals( mailingList.getDescription( ), storedMailling.getDescription( ) );
        }
    }
    @Test
    public void testDoModifyMailingListNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( "name", mailingList.getName( ) + "_mod" );
        request.setParameter( "description", mailingList.getDescription( ) + "_mod" );
        request.setParameter( "workgroup", AdminWorkgroupService.ALL_GROUPS );

        MailingList storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
        assertEquals( mailingList.getName( ), storedMailling.getName( ) );
        assertEquals( mailingList.getDescription( ), storedMailling.getDescription( ) );
        try
        {
            bean.doModifyMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            storedMailling = MailingListHome.findByPrimaryKey( mailingList.getId( ) );
            assertEquals( mailingList.getName( ), storedMailling.getName( ) );
            assertEquals( mailingList.getDescription( ), storedMailling.getDescription( ) );
        }
    }
    @Test
    public void testGetConfirmRemoveMailingList( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );

        bean.getConfirmRemoveMailingList( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getRequestParameters( ).containsKey( "id_mailinglist" ) );
        assertEquals( Integer.toString( mailingList.getId( ) ), message.getRequestParameters( ).get( "id_mailinglist" ) );
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ),
                "The confirmation must post the token checked by the removal" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, (String) message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
        assertTrue( _securityTokenService.validate( request, "jsp/admin/mailinglist/DoRemoveMailingList.jsp" ) );
    }
    @Test
    public void testGetConfirmRemoveMailingListWithoutId( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        bean.getConfirmRemoveMailingList( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }

    @Test
    public void testGetConfirmRemoveMailingListUnknownId( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) + 1000 ) );
        bean.getConfirmRemoveMailingList( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }

    @Test
    public void testDoRemoveMailingList( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/mailinglist/DoRemoveMailingList.jsp" ) );

        assertNotNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
        bean.doRemoveMailingList( request );
        assertNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
    }
    @Test
    public void testDoRemoveMailingListInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/mailinglist/DoRemoveMailingList.jsp" ) + "b" );

        assertNotNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
        try
        {
            bean.doRemoveMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
        }
    }
    @Test
    public void testDoRemoveMailingListNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );

        assertNotNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
        try
        {
            bean.doRemoveMailingList( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( MailingListHome.findByPrimaryKey( mailingList.getId( ) ) );
        }
    }

    /**
     * The error message of the modification of a mailing list leads back to its modification form when there is no page to go back to
     */
    @Test
    public void testDoModifyMailingListMissingFieldReturnsToTheModificationScreen( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "id_mailinglist", Integer.toString( mailingList.getId( ) ) );

        bean.doModifyMailingList( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/mailinglist/ModifyMailingList.jsp?id_mailinglist=" + mailingList.getId( ) ),
                message.getBackUrl( ) );
    }
}
