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

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.api.user.UserRole;
import fr.paris.lutece.portal.business.portlet.AliasPortlet;
import fr.paris.lutece.portal.business.portlet.AliasPortletHome;
import fr.paris.lutece.portal.business.portlet.IPortletInterfaceDAO;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.business.portlet.PortletTypeHome;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.util.BeanUtils;
import fr.paris.lutece.portal.service.util.RemovalListener;
import fr.paris.lutece.portal.service.util.RemovalListenerService;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Test the AdminPagePortletJspBean class
 */
public class AdminPagePortletJspBeanTest extends LuteceTestCase
{

    /** status request parameter */
    private static final String PORTLET_STATUS = "status";
    
    private @Inject ISecurityTokenService _securityTokenService;

    @Inject 
    @Named(BeanUtils.BEAN_PORTLET_REMOVAL_SERVICE)
    private RemovalListenerService _removalListenerService;
    @Inject
    private AdminPagePortletJspBean bean;
    private final List<String> _listCreatedPortletTypes = new ArrayList<>( );

    /**
     * Removes the portlet types created by the test with their portlets, also when the test removed the portlet itself or failed before
     * removing it
     */
    @AfterEach
    public void removePortletTypes( )
    {
        PortletHome portletHome = new TestPortletHome( );
        for ( String strPortletTypeId : _listCreatedPortletTypes )
        {
            for ( Portlet portlet : PortletHome.findByType( strPortletTypeId ) )
            {
                portletHome.remove( portlet );
            }
            PortletTypeHome.remove( strPortletTypeId );
        }
        _listCreatedPortletTypes.clear( );
    }

    /**
     * Test when no parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusNoParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String url = bean.getModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when no status parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusNoStatusParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PORTLET_ID, "1" );
        String url = bean.getModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when no portlet_id parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusNoPortletParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
        String url = bean.getModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the status is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusInvalidStatus( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, "999999999" );
            String url = bean.getModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the portlet_id is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusInvalidPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PORTLET_ID, "NOT_NUMERIC" );
        request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
        String url = bean.getModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet does not exist
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatusInexistantPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, "31415925" );
            request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
            String url = bean.getModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the user does not have the right ro manage portlets
     */
    @Test
    public void testGetModifyPortletStatusNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
            AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
            bean.getModifyPortletStatus( request );
            fail( "Should not have been able to modify the portlet" );
        }
        catch( AccessDeniedException e )
        {
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetModifyPortletStatus( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
            AdminUserUtils.registerAdminUser( request, user );
            String url = bean.getModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
            assertEquals( message.getType( ), AdminMessage.TYPE_CONFIRMATION );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when no parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusNoParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
        String url = bean.doModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when no status parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusNoStatusParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
        request.addParameter( Parameters.PORTLET_ID, "1" );
        String url = bean.doModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when no portlet_id parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusNoPortletParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
        String url = bean.doModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the status is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusInvalidStatus( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, "999999999" );
            String url = bean.doModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the portlet_id is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusInvalidPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
        request.addParameter( Parameters.PORTLET_ID, "NOT_NUMERIC" );
        request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
        String url = bean.doModifyPortletStatus( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet does not exist
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusInexistantPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, "31415925" );
            request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
            String url = bean.doModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the user does not have the right ro manage portlets
     */
    @Test
    public void testDoModifyPortletStatusNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( Portlet.STATUS_PUBLISHED ) );
            AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
            bean.doModifyPortletStatus( request );
            fail( "Should not have been able to modify the portlet" );
        }
        catch( AccessDeniedException e )
        {
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatus( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            int nStatus = portlet.getStatus( );
            int nNewStatus = nStatus == Portlet.STATUS_PUBLISHED ? Portlet.STATUS_UNPUBLISHED : Portlet.STATUS_PUBLISHED;
            user = getAdminUser( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( nNewStatus ) );
            AdminUserUtils.registerAdminUser( request, user );
            String url = bean.doModifyPortletStatus( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNull( message );
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertNotNull( storedPortlet );
            assertEquals( nNewStatus, storedPortlet.getStatus( ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when no token
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusNoCSRFToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        int nStatus = 0;
        try
        {
            portlet = getPortlet( );
            nStatus = portlet.getStatus( );
            int nNewStatus = nStatus == Portlet.STATUS_PUBLISHED ? Portlet.STATUS_UNPUBLISHED : Portlet.STATUS_PUBLISHED;
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( nNewStatus ) );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doModifyPortletStatus( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertNotNull( storedPortlet );
            assertEquals( nStatus, storedPortlet.getStatus( ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when invalid token
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoModifyPortletStatusInvalidCSRFToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        int nStatus = 0;
        try
        {
            portlet = getPortlet( );
            nStatus = portlet.getStatus( );
            int nNewStatus = nStatus == Portlet.STATUS_PUBLISHED ? Portlet.STATUS_UNPUBLISHED : Portlet.STATUS_PUBLISHED;
            user = getAdminUser( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletStatus.jsp" ) + "b" );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( PORTLET_STATUS, Integer.toString( nNewStatus ) );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doModifyPortletStatus( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertNotNull( storedPortlet );
            assertEquals( nStatus, storedPortlet.getStatus( ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test the move of a portlet
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoUpdatePortletPosition( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            int nNewColumn = portlet.getColumn( ) + 1;
            user = getAdminUser( );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletPosition.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( Parameters.COLUMN, Integer.toString( nNewColumn ) );
            request.addParameter( Parameters.ORDER, "1" );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doUpdatePortletPosition( request );
            assertNull( AdminMessageService.getMessage( request ) );
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertEquals( nNewColumn, storedPortlet.getColumn( ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test the move of a portlet without token
     */
    @Test
    public void testDoUpdatePortletPositionNoCSRFToken( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        int nColumn = 0;
        try
        {
            portlet = getPortlet( );
            nColumn = portlet.getColumn( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( Parameters.COLUMN, Integer.toString( nColumn + 1 ) );
            request.addParameter( Parameters.ORDER, "1" );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doUpdatePortletPosition( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertEquals( nColumn, storedPortlet.getColumn( ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test the move of a portlet without the right to manage it
     */
    @Test
    public void testDoUpdatePortletPositionNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        int nColumn = portlet.getColumn( );
        try
        {
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoModifyPortletPosition.jsp" ) );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( Parameters.COLUMN, Integer.toString( nColumn + 1 ) );
            request.addParameter( Parameters.ORDER, "1" );
            AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
            bean.doUpdatePortletPosition( request );
            fail( "Should not have been able to move the portlet" );
        }
        catch( AccessDeniedException e )
        {
            Portlet storedPortlet = PortletHome.findByPrimaryKey( portlet.getId( ) );
            assertEquals( nColumn, storedPortlet.getColumn( ) );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when no parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortletNoParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String url = bean.getRemovePortlet( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet_id is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortletInvalidPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PORTLET_ID, "NOT_NUMERIC" );
        String url = bean.getRemovePortlet( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet does not exist
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortletInexistantPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, "31415925" );
            String url = bean.getRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the user does not have the right ro manage portlets
     */
    @Test
    public void testGetRemovePortletNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
            bean.getRemovePortlet( request );
            fail( "Should not have been able to modify the portlet" );
        }
        catch( AccessDeniedException e )
        {
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortlet( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            AdminUserUtils.registerAdminUser( request, user );
            String url = bean.getRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_CONFIRMATION );
            assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
            ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
            for ( ReferenceItem lang : listLanguages )
            {
                assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( portlet.getName( ) ) );
            }
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortletWithAlias( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            getAlias( portlet );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            AdminUserUtils.registerAdminUser( request, user );
            String url = bean.getRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
            assertEquals( message.getType( ), AdminMessage.TYPE_CONFIRMATION );
            ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
            for ( ReferenceItem lang : listLanguages )
            {
                assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( portlet.getName( ) ) );
            }
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testGetRemovePortletWithPortletRemovalListener( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            AdminUserUtils.registerAdminUser( request, user );
            final int nPortletId = portlet.getId( );
            final String removalRefusedMessage = "REMOVAL_REFUSED_" + nPortletId;
            _removalListenerService.registerListener( new RemovalListener( )
            {
                // removalListener cannot be unregistered. Try not to interfere with other tests
                private boolean first = true;

                @Override
                public String getRemovalRefusedMessage( String id, Locale locale )
                {
                    return removalRefusedMessage;
                }

                @Override
                public boolean canBeRemoved( String id )
                {
                    // always allow removal after first use
                    boolean res = !first || !id.equals( Integer.toString( nPortletId ) );
                    first = false;
                    return res;
                }
            } );
            String url = bean.getRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
            assertEquals( message.getType( ), AdminMessage.TYPE_STOP );
            ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
            for ( ReferenceItem lang : listLanguages )
            {
                assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( portlet.getName( ) ) );
                assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( removalRefusedMessage ) );
            }
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when no parameter given
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortletNoParam( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
        String url = bean.doRemovePortlet( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet_id is invalid
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortletInvalidPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
        request.addParameter( Parameters.PORTLET_ID, "NOT_NUMERIC" );
        String url = bean.doRemovePortlet( request );
        assertNotNull( url );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
    }

    /**
     * Test when the portlet does not exist
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortletInexistantPortletID( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, "31415925" );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
            String url = bean.doRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( message.getType( ), AdminMessage.TYPE_ERROR );
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when the user does not have the right ro manage portlets
     */
    @Test
    public void testDoRemovePortletNoRight( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = getPortlet( );
        try
        {
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
            AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
            bean.doRemovePortlet( request );
            fail( "Should not have been able to modify the portlet" );
        }
        catch( AccessDeniedException e )
        {
        }
        finally
        {
            removePortlet( portlet );
        }
    }

    /**
     * Test when all conditions are met
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortlet( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
            AdminUserUtils.registerAdminUser( request, user );
            String url = bean.doRemovePortlet( request );
            assertNotNull( url );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNull( message );
            assertNull( PortletHome.findByPrimaryKey( portlet.getId( ) ), "Portlet was not removed" );
            portlet = null;
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when no CSRF token
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortletNoCSRFToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doRemovePortlet( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( PortletHome.findByPrimaryKey( portlet.getId( ) ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Test when invalid CSRF token
     * 
     * @throws AccessDeniedException
     *             should not happen
     */
    @Test
    public void testDoRemovePortletInvalidCSRFToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Portlet portlet = null;
        AdminUser user = null;
        try
        {
            portlet = getPortlet( );
            user = getAdminUser( );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) + "b" );
            AdminUserUtils.registerAdminUser( request, user );
            bean.doRemovePortlet( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( PortletHome.findByPrimaryKey( portlet.getId( ) ) );
        }
        finally
        {
            if ( portlet != null )
            {
                removePortlet( portlet );
            }
            if ( user != null )
            {
                removeUser( user );
            }
        }
    }

    /**
     * Get an admin user with a Role which can manage portlets
     * 
     * @return the admin user
     */
    private AdminUser getAdminUser( )
    {
        String strRoleKey = "ROLE_" + new BigInteger( 40, new SecureRandom( ) ).toString( 32 );
        RBAC rbac = new RBAC( );
        rbac.setResourceTypeKey( PortletType.RESOURCE_TYPE );
        rbac.setPermissionKey( PortletResourceIdService.PERMISSION_MANAGE );
        rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        rbac.setRoleKey( strRoleKey );
        RBACHome.create( rbac );
        RBACRole role = new RBACRole( );
        role.setKey( strRoleKey );
        role.setDescription( strRoleKey );
        AdminUser user = new AdminUser( );
        Map<String, RBACRole> roles = new HashMap<>( );
        roles.put( strRoleKey, role );
        user.setRoles( roles );
        return user;
    }

    /**
     * Remove objects persisted with the test user
     * 
     * @param user
     *            the test user
     */
    private void removeUser( AdminUser user )
    {
        Map<String, UserRole> roles = user.getUserRoles( );
        for ( String roleKey : roles.keySet( ) )
        {
            RBACHome.removeForRoleKey( roleKey );
        }
    }

    /**
     * Remove the test portlet
     * 
     * @param portlet
     *            the test portlet
     */
    private void removePortlet( Portlet portlet )
    {
        PortletType portletType = PortletTypeHome.findByPrimaryKey( portlet.getPortletTypeId( ) );
        PortletHome portletHome = new TestPortletHome( );
        portletHome.remove( portlet );
        PortletTypeHome.remove( portletType.getId( ) );
    }

    /**
     * Get a test portlet
     * 
     * @return a test portlet
     */
    private Portlet getPortlet( )
    {
        return getPortlet( 0 );
    }

    private Portlet getPortlet( int nPageId )
    {
        PortletType portletType = new PortletType( );
        String strPortletTypeID = "TEST_" + new BigInteger( 40, new SecureRandom( ) ).toString( 32 );
        portletType.setId( strPortletTypeID );
        portletType.setHomeClass( TestPortletHome.class.getName( ) );
        PortletTypeHome.create( portletType );
        _listCreatedPortletTypes.add( strPortletTypeID );
        Portlet portlet = new TestPortlet( portletType );
        portlet.setStatus( Portlet.STATUS_UNPUBLISHED );
        portlet.setName( strPortletTypeID );
        portlet.setAcceptAlias( 1 );
        portlet.setPageId( nPageId );
        PortletHome portletHome = new TestPortletHome( );
        portletHome.create( portlet );
        return portlet;
    }

    private Portlet getAlias( Portlet portlet )
    {
        AliasPortlet aliasPortlet = new AliasPortlet( );
        aliasPortlet.setPageId( portlet.getPageId( ) );
        aliasPortlet.setName( "ALIAS_" + portlet.getName( ) );
        aliasPortlet.setAliasId( portlet.getId( ) );
        aliasPortlet.setStyleId( portlet.getStyleId( ) );
        AliasPortletHome.getInstance( ).create( aliasPortlet );
        return aliasPortlet;
    }

    /**
     * Test portlet
     */
    private static final class TestPortlet extends Portlet
    {

        /**
         * Constructor
         * 
         * @param type
         *            the portlet type
         */
        TestPortlet( PortletType type )
        {
            setPortletTypeId( type.getId( ) );
        }

        @Override
        public String getXml( HttpServletRequest request ) throws SiteMessageException
        {
            return null;
        }

        @Override
        public String getXmlDocument( HttpServletRequest request ) throws SiteMessageException
        {
            return null;
        }

        @Override
        public void remove( )
        {
            new TestPortletHome( ).remove( this );
            ;
        }

    }

    /**
     * The test portlet home
     */
    public static final class TestPortletHome extends PortletHome
    {

        @Override
        public IPortletInterfaceDAO getDAO( )
        {
            return new TestPortletInterfaceDAO( );
        }

        @Override
        public String getPortletTypeId( )
        {
            throw new UnsupportedOperationException( );
        }
    }

    /**
     * The test portlet DAO
     */
    private static final class TestPortletInterfaceDAO implements IPortletInterfaceDAO
    {

        private static final Map<Integer, Portlet> _storage = new HashMap<>( );

        @Override
        public void insert( Portlet portlet )
        {
            _storage.put( portlet.getId( ), portlet );
        }

        @Override
        public void delete( int nPortletId )
        {
            _storage.remove( nPortletId );
        }

        @Override
        public Portlet load( int nPortletId )
        {
            return _storage.get( nPortletId );
        }

        @Override
        public void store( Portlet portlet )
        {
            _storage.put( portlet.getId( ), portlet );
        }

    }

    /**
     * The error message of the removal of an unknown portlet leads back to the site management when there is no page to go back to
     */
    @Test
    public void testGetRemovePortletNoParamReturnsToTheSiteManagement( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.getRemovePortlet( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/site/AdminSite.jsp" ), message.getBackUrl( ) );
    }

    /**
     * The actions on a portlet (removal, status, position) need the page of the portlet in the perimeter of the user (PAGE VIEW on its
     * authorization node), not only the permission on the portlet type
     */
    @Test
    public void testPortletActionsNeedThePagePermission( ) throws AccessDeniedException
    {
        fr.paris.lutece.portal.business.page.Page page = new fr.paris.lutece.portal.business.page.Page( );
        page.setParentPageId( fr.paris.lutece.portal.service.portal.PortalService.getRootPageId( ) );
        page.setName( "junit protected page" );
        // a page is read with its template (join): the template of the root page
        page.setPageTemplateId( fr.paris.lutece.portal.business.page.PageHome.findByPrimaryKey( fr.paris.lutece.portal.service.portal.PortalService.getRootPageId( ) ).getPageTemplateId( ) );
        fr.paris.lutece.portal.business.page.PageHome.create( page );
        fr.paris.lutece.portal.business.page.PageHome.updateAuthorizationNode( page.getId( ), page.getId( ) );
        Portlet portlet = getPortlet( page.getId( ) );
        // permission on every portlet type, nothing on the page
        AdminUser user = getAdminUser( );
        try
        {
            assertEquals( page.getId( ), fr.paris.lutece.portal.business.page.PageHome.findByPrimaryKey( page.getId( ) ).getIdAuthorizationNode( ), "node stored" );
            assertEquals( page.getId( ), PortletHome.findByPrimaryKey( portlet.getId( ) ).getPageId( ), "portlet on the protected page" );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUser( request, user );
            request.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePortlet.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doRemovePortlet( request ), "removal" );
            assertNotNull( PortletHome.findByPrimaryKey( portlet.getId( ) ), "portlet not removed" );

            int nStatusBefore = PortletHome.findByPrimaryKey( portlet.getId( ) ).getStatus( );
            MockHttpServletRequest statusRequest = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUser( statusRequest, user );
            statusRequest.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            statusRequest.addParameter( PORTLET_STATUS, Integer.toString( nStatusBefore == Portlet.STATUS_PUBLISHED ? Portlet.STATUS_UNPUBLISHED : Portlet.STATUS_PUBLISHED ) );
            statusRequest.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( statusRequest, "jsp/admin/site/DoModifyPortletStatus.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyPortletStatus( statusRequest ), "status" );
            assertEquals( nStatusBefore, PortletHome.findByPrimaryKey( portlet.getId( ) ).getStatus( ), "status unchanged" );

            MockHttpServletRequest positionRequest = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUser( positionRequest, user );
            positionRequest.addParameter( Parameters.PORTLET_ID, Integer.toString( portlet.getId( ) ) );
            positionRequest.addParameter( Parameters.COLUMN, Integer.toString( portlet.getColumn( ) + 1 ) );
            positionRequest.addParameter( Parameters.ORDER, "1" );
            positionRequest.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( positionRequest, "jsp/admin/site/DoModifyPortletPosition.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doUpdatePortletPosition( positionRequest ), "position" );
            assertEquals( portlet.getColumn( ), PortletHome.findByPrimaryKey( portlet.getId( ) ).getColumn( ), "column unchanged" );
        }
        finally
        {
            removePortlet( portlet );
            removeUser( user );
            fr.paris.lutece.portal.business.page.PageHome.remove( page.getId( ) );
        }
    }
}
