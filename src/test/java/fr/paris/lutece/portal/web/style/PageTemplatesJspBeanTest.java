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
package fr.paris.lutece.portal.web.style;

import java.util.List;
import org.apache.logging.log4j.Level;
import fr.paris.lutece.portal.service.init.LogCapture;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.style.PageTemplate;
import fr.paris.lutece.portal.business.style.PageTemplateHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * PageTemplatesJspBeanTest Test Class
 *
 */
public class PageTemplatesJspBeanTest extends LuteceTestCase
{
    private static final String TEST_PAGE_TEMPLATE_ID = "1"; // Page template one column
    private MockHttpServletRequest request;
    private PageTemplatesJspBean instance;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), PageTemplatesJspBean.RIGHT_MANAGE_PAGE_TEMPLATES );
        instance = new PageTemplatesJspBean( );
        instance.init( request, PageTemplatesJspBean.RIGHT_MANAGE_PAGE_TEMPLATES );
    }

    /**
     * Test of getManagePageTemplate method, of class fr.paris.lutece.portal.web.style.PageTemplatesJspBean.
     */
    @Test
    public void testGetManagePageTemplate( ) throws AccessDeniedException
    {
        assertTrue( StringUtils.isNotEmpty( instance.getManagePageTemplate( request ) ) );
    }

    /**
     * Test of getModifyPageTemplate method, of class fr.paris.lutece.portal.web.style.PageTemplatesJspBean.
     */
    @Test
    public void testGetModifyPageTemplate( ) throws AccessDeniedException
    {
        request.addParameter( Parameters.PAGE_TEMPLATE_ID, TEST_PAGE_TEMPLATE_ID );
        assertTrue( StringUtils.isNotEmpty( instance.getModifyPageTemplate( request ) ) );
    }

    /**
     * Test of doModifyPageTemplate method, of fr.paris.lutece.portal.web.style.PageTemplatesJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoModifyPageTemplate( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        PageTemplateHome.create( pageTemplate );

        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( pageTemplate.getId( ) )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_DESCRIPTION, new String [ ] {
                desc + "mod"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/style/modify_page_template.html" )
        } );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters );
        try
        {
            assertEquals( desc, PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
            instance.doModifyPageTemplate( multipartRequest );
            assertEquals( desc + "mod", PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoModifyPageTemplateInvalidToken( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        PageTemplateHome.create( pageTemplate );

        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( pageTemplate.getId( ) )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_DESCRIPTION, new String [ ] {
                desc + "mod"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/style/modify_page_template.html" ) + "b"
        } );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters );
        try
        {
            assertEquals( desc, PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
            instance.doModifyPageTemplate( multipartRequest );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( desc, PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoModifyPageTemplateNoToken( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        PageTemplateHome.create( pageTemplate );

        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( pageTemplate.getId( ) )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_DESCRIPTION, new String [ ] {
                desc + "mod"
        } );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters );
        try
        {
            assertEquals( desc, PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
            instance.doModifyPageTemplate( multipartRequest );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( desc, PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ).getDescription( ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testGetConfirmRemovePageTemplate( )
    {
        request.addParameter( Parameters.PAGE_TEMPLATE_ID, TEST_PAGE_TEMPLATE_ID );
        instance.getConfirmRemovePageTemplate( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        if ( message.getRequestParameters( ) != null )
        {
            assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
            assertEquals( TEST_PAGE_TEMPLATE_ID, message.getRequestParameters( ).get( Parameters.PAGE_TEMPLATE_ID ) );
        }
    }

    @Test
    public void testGetConfirmRemovePageTemplateNamesTheFiles( )
    {
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( getRandomName( ) );
        pageTemplate.setFile( "junit_file.html" );
        pageTemplate.setPicture( "junit_picture.png" );
        PageTemplateHome.create( pageTemplate );
        try
        {
            request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( pageTemplate.getId( ) ) );
            instance.getConfirmRemovePageTemplate( request );
            String strText = AdminMessageService.getMessage( request ).getText( Locale.FRENCH );
            assertTrue( strText.contains( "junit_file.html" ) && strText.contains( "junit_picture.png" ) );
            assertFalse( strText.contains( "{0}" ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoRemovePageTemplate( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        pageTemplate.setFile( "junit" );
        pageTemplate.setPicture( "junit" );
        PageTemplateHome.create( pageTemplate );

        request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( pageTemplate.getId( ) ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/style/DoRemovePageTemplate.jsp" ) );
        try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            instance.doRemovePageTemplate( request );
            List<String> listMessages = capture.messages( Level.INFO );
            assertEquals( 1, listMessages.size( ) );
            assertTrue( listMessages.get( 0 ).contains( "|DELETE|lutece.admin.removePageTemplate|" )
                    && listMessages.get( 0 ).contains( "{\"file\":\"junit\",\"id_page_template\":" + pageTemplate.getId( ) + "}" ) && !listMessages.get( 0 ).contains( desc ),
                    listMessages.get( 0 ) );
            assertNull( PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoRemovePageTemplateUsed( ) throws AccessDeniedException
    {
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( getRandomName( ) );
        pageTemplate.setFile( "junit" );
        pageTemplate.setPicture( "junit" );
        PageTemplateHome.create( pageTemplate );
        Page page = new Page( );
        page.setParentPageId( PortalService.getRootPageId( ) );
        page.setPageTemplateId( pageTemplate.getId( ) );
        page.setName( pageTemplate.getDescription( ) );
        page.setDescription( pageTemplate.getDescription( ) );
        page.setDateUpdate( new Timestamp( System.currentTimeMillis( ) ) );
        PageHome.create( page );

        request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( pageTemplate.getId( ) ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/style/DoRemovePageTemplate.jsp" ) );
        try
        {
            instance.doRemovePageTemplate( request );
            assertNotNull( PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ) );
            assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
        }
        finally
        {
            PageHome.remove( page.getId( ) );
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoRemovePageTemplateInvalidToken( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        pageTemplate.setFile( "junit" );
        pageTemplate.setPicture( "junit" );
        PageTemplateHome.create( pageTemplate );

        request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( pageTemplate.getId( ) ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/style/DoRemovePageTemplate.jsp" ) + "b" );
        try
        {
            instance.doRemovePageTemplate( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    @Test
    public void testDoRemovePageTemplateNoToken( ) throws AccessDeniedException
    {
        final String desc = getRandomName( );
        PageTemplate pageTemplate = new PageTemplate( );
        pageTemplate.setDescription( desc );
        pageTemplate.setFile( "junit" );
        pageTemplate.setPicture( "junit" );
        PageTemplateHome.create( pageTemplate );

        request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( pageTemplate.getId( ) ) );
        try
        {
            instance.doRemovePageTemplate( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( PageTemplateHome.findByPrimaryKey( pageTemplate.getId( ) ) );
        }
        finally
        {
            PageTemplateHome.remove( pageTemplate.getId( ) );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }

    /**
     * The refusal to remove a page template used by a page leads back to the page templates management when there is no page to go back to
     */
    @Test
    public void testGetConfirmRemoveUsedPageTemplateReturnsToTheManagement( )
    {
        int nUsedTemplateId = PageHome.getPage( PortalService.getRootPageId( ) ).getPageTemplateId( );
        request.addParameter( Parameters.PAGE_TEMPLATE_ID, Integer.toString( nUsedTemplateId ) );

        instance.getConfirmRemovePageTemplate( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        assertEquals( instance.getHomeUrl( request ), message.getBackUrl( ) );
    }
}
