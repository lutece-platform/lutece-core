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
package fr.paris.lutece.portal.web;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.test.mocks.MockServletConfig;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * PortalJspBean Test Class
 *
 */
public class PortalJspBeanTest extends LuteceTestCase
{
    /**
     * Test of getContent method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetContent( ) throws Exception
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        LocalVariables.setLocal( new MockServletConfig( ), request, new MockHttpServletResponse( ) );
        PortalJspBean instance = new PortalJspBean( );

        String result = instance.getContent( request );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Test of getStartUpFailurePage method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetStartUpFailurePage( )
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        PortalJspBean instance = new PortalJspBean( );
        String result = instance.getStartUpFailurePage( request );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Test of getError500Page method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetError500Page( )
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        PortalJspBean instance = new PortalJspBean( );
        String result = instance.getError500Page( request, "Cause" );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Without the property error.page.debug, the cause of an error 500 is not shown
     */
    @Test
    public void testError500CauseHiddenByDefault( )
    {
        String strBefore = System.getProperty( "error.page.debug" );
        System.setProperty( "error.page.debug", "" );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            String strPage = new PortalJspBean( ).getError500Page( request, new Exception( "junit-secret-cause" ) );
            assertFalse( strPage.contains( "junit-secret-cause" ), "cause hidden" );
        }
        finally
        {
            if ( strBefore == null )
            {
                System.getProperties( ).remove( "error.page.debug" );
            }
            else
            {
                System.setProperty( "error.page.debug", strBefore );
            }
        }
    }

    /**
     * Test of getError404Page method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetError404Page( )
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        PortalJspBean instance = new PortalJspBean( );
        String result = instance.getError404Page( request );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Test of getCredits method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetCredits( )
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        PortalJspBean instance = new PortalJspBean( );
        String result = instance.getCredits( request );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Test of getLegalInfos method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
	@Test
    public void testGetLegalInfos( )
    {
        HttpServletRequest request = new MockHttpServletRequest( );
        PortalJspBean instance = new PortalJspBean( );
        String result = instance.getLegalInfos( request );
        assertTrue( StringUtils.isNotEmpty( result ) );
    }

    /**
     * Test of redirectLogin method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
    @Test
    public void testRedirectLogin( )
    {
        if ( SecurityService.isAuthenticationEnable( ) )
        {
            HttpServletRequest request = new MockHttpServletRequest( );
            PortalJspBean instance = new PortalJspBean( );
            String result = instance.redirectLogin( request );
            assertTrue( StringUtils.isNotEmpty( result ) );
        }
    }

    /**
     * Test of getLoginNextUrl method, of class fr.paris.lutece.portal.web.PortalJspBean.
     */
    @Test
    public void testGetLoginNextUrl( )
    {
        if ( SecurityService.isAuthenticationEnable( ) )
        {
            HttpServletRequest request = new MockHttpServletRequest( );
            PortalJspBean.getLoginNextUrl( request );
        }
    }

    @AfterEach
    public void tearDown( ) throws Exception
    {
        LocalVariables.setLocal( null, null, null );
    }

    /**
     * The 403 page explains the refusal and offers to go back
     */
    @Test
    public void testGetError403Page( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strHtml = new PortalJspBean( ).getError403Page( request );

        assertNotNull( strHtml );
        assertFalse( strHtml.contains( "#i18n{" ) );
    }

    /**
     * The 429 page explains the refusal and asks to wait before sending again
     */
    @Test
    public void testGetError429Page( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strHtml = new PortalJspBean( ).getError429Page( request );

        assertNotNull( strHtml );
        assertFalse( strHtml.contains( "#i18n{" ) );
    }

    /**
     * A status below 500 sent without exception and rendered by the error 500 page is not logged as an error
     */
    @Test
    public void testError500PageWithStatusBelow500LogsNoError( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setAttribute( RequestDispatcher.ERROR_STATUS_CODE, 429 );
        request.setAttribute( RequestDispatcher.ERROR_REQUEST_URI, "/jsp/admin/plugins/forms/DoImport.jsp" );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            String strHtml = new PortalJspBean( ).getError500Page( request, (Throwable) null );

            assertTrue( StringUtils.isNotEmpty( strHtml ) );
            assertTrue( capture.getErrors( ).isEmpty( ), "no error logged: " + capture.getErrors( ) );
        }
    }

    /**
     * A throwable without stack trace is logged with its class and its message instead of being lost
     */
    @Test
    public void testError500PageWithThrowableWithoutStackTrace( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Exception exception = new IllegalStateException( "junit-no-stack-trace" )
        {
            private static final long serialVersionUID = 1L;

            @Override
            public StackTraceElement [ ] getStackTrace( )
            {
                return null;
            }
        };

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            String strHtml = new PortalJspBean( ).getError500Page( request, exception );

            assertTrue( StringUtils.isNotEmpty( strHtml ) );
            assertEquals( 1, capture.getErrors( ).size( ), "one error logged: " + capture.getErrors( ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( exception.getClass( ).getName( ) ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( "junit-no-stack-trace" ) );
        }
    }
}
