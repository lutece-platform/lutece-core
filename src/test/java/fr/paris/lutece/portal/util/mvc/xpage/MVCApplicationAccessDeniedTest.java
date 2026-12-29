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
package fr.paris.lutece.portal.util.mvc.xpage;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.RequestParam;
import fr.paris.lutece.portal.util.mvc.commons.annotations.ResponseBody;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.xpage.annotations.Controller;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.xpages.XPage;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;

/**
 * A controller of an XPage refusing a request (invalid security token checked by the plugin, object not allowed) answers 403, not a server
 * error
 */
public class MVCApplicationAccessDeniedTest extends LuteceTestCase
{
    private static final String XPAGE = "junitrefusal";

    @Controller( xpageName = XPAGE )
    public static class RefusingXPage extends MVCApplication
    {
        private static final long serialVersionUID = 1L;
        private boolean _bWritten;

        @Action( "doRefused" )
        public XPage doRefused( HttpServletRequest request ) throws AccessDeniedException
        {
            throw new AccessDeniedException( "Invalid security token" );
        }

        @View( value = "refusedView", defaultView = true )
        public XPage getRefusedView( HttpServletRequest request ) throws AccessDeniedException
        {
            throw new AccessDeniedException( "Object not allowed" );
        }

        @View( "required" )
        public XPage getRequired( @RequestParam( "id_object" ) int nId )
        {
            return new XPage( );
        }

        @View( "requiredBody" )
        @ResponseBody
        public String getRequiredBody( @RequestParam( "id_object" ) int nId )
        {
            return "body";
        }

        @Action( "doRequired" )
        public XPage doRequired( @RequestParam( "id_object" ) int nId )
        {
            return new XPage( );
        }

        @Action( "doDone" )
        public XPage doDone( HttpServletRequest request )
        {
            _bWritten = true;
            return new XPage( );
        }
    }

    /**
     * Keeps the code given to sendError
     */
    private static final class ErrorResponse extends jakarta.servlet.http.HttpServletResponseWrapper
    {
        private int _nError;

        ErrorResponse( )
        {
            super( new MockHttpServletResponse( ) );
        }

        @Override
        public void sendError( int nCode ) throws java.io.IOException
        {
            _nError = nCode;
        }

        @Override
        public void sendError( int nCode, String strMessage ) throws java.io.IOException
        {
            _nError = nCode;
        }

        int getError( )
        {
            return _nError;
        }
    }

    private ErrorResponse call( RefusingXPage xpage, String strParameter, String strValue ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setParameter( "page", XPAGE );
        if ( strParameter != null )
        {
            request.setParameter( strParameter, strValue );
        }
        ErrorResponse response = new ErrorResponse( );
        LocalVariables.setLocal( null, request, response );
        try
        {
            xpage.getPage( request, 0, null );
        }
        finally
        {
            LocalVariables.setLocal( null, null, null );
        }
        return response;
    }

    @Test
    public void testRefusedActionAnswers403( ) throws Exception
    {
        assertEquals( 403, call( new RefusingXPage( ), "action", "doRefused" ).getError( ) );
    }

    @Test
    public void testRefusedViewAnswers403( ) throws Exception
    {
        assertEquals( 403, call( new RefusingXPage( ), null, null ).getError( ) );
    }

    /**
     * A request without a required parameter is an error of the request (400), not of the server (500)
     */
    @Test
    public void testMissingParameterAnswers400( ) throws Exception
    {
        assertEquals( 400, call( new RefusingXPage( ), "view", "required" ).getError( ) );
        assertEquals( 400, call( new RefusingXPage( ), "view", "requiredBody" ).getError( ) );
        assertEquals( 400, call( new RefusingXPage( ), "action", "doRequired" ).getError( ) );
    }

    /**
     * The view of the message boxes called without any message box (URL typed by a visitor) shows the default view, not a server error
     */
    @Test
    public void testMessageBoxViewWithoutMessageBox( ) throws Exception
    {
        assertEquals( "the default view answers", 403, call( new RefusingXPage( ), "view", "messageBox" ).getError( ) );
    }

    @Test
    public void testOtherActionsUnchanged( ) throws Exception
    {
        RefusingXPage xpage = new RefusingXPage( );
        assertNotEquals( 403, call( xpage, "action", "doDone" ).getError( ) );
        assertTrue( xpage._bWritten );
    }
}
