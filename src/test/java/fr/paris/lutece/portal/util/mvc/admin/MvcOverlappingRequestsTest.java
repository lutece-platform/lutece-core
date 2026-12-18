/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 * License 1.0
 */
package fr.paris.lutece.portal.util.mvc.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.inject.Inject;

/**
 * LUT-36229: an admin bean is session scoped, so one instance serves every request of a session. When a second request runs while the
 * first one is still inside the controller (double click, two tabs), the first request must still write and redirect on its own
 * response, and the response of the second one must not receive anything from the first.
 */
public class MvcOverlappingRequestsTest extends LuteceTestCase
{
    private static final String PARAMETER_VIEW = "view";

    @Inject
    private TestOverlapController _bean;

    /**
     * A mock response that records the redirections sent to it.
     */
    private static final class RecordingResponse extends MockHttpServletResponse
    {
        private final List<String> _listRedirects = new ArrayList<>( );

        @Override
        public void sendRedirect( String strLocation ) throws IOException
        {
            _listRedirects.add( strLocation );
        }

        List<String> getRedirects( )
        {
            return _listRedirects;
        }
    }

    private static MockHttpServletRequest newRequest( String strView )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = new AdminUser( );
        user.setAccessCode( "test_mvc" );
        user.setLocale( Locale.FRENCH );
        AdminUserUtils.registerAdminUserWithRight( request, user, TestOverlapController.RIGHT );
        request.setParameter( PARAMETER_VIEW, strView );
        return request;
    }

    /**
     * Runs the second request to its end on the same bean instance.
     */
    private Runnable secondRequest( TestOverlapController bean, String strView, RecordingResponse response )
    {
        return ( ) -> {
            try
            {
                assertNull( bean.processController( newRequest( strView ), response ), "the second request writes its response itself" );
            }
            catch( AccessDeniedException e )
            {
                throw new IllegalStateException( e );
            }
        };
    }

    @Test
    public void testRedirectGoesToTheResponseOfItsOwnRequest( ) throws Exception
    {
        RecordingResponse responseFirst = new RecordingResponse( );
        RecordingResponse responseSecond = new RecordingResponse( );
        _bean.setHook( secondRequest( _bean, TestOverlapController.VIEW_REDIRECT, responseSecond ) );

        assertNull( _bean.processController( newRequest( TestOverlapController.VIEW_OVERLAP_REDIRECT ), responseFirst ) );

        assertEquals( List.of( TestOverlapController.TARGET_FIRST ), responseFirst.getRedirects( ),
                "the first request must be redirected on its own response" );
        assertEquals( List.of( TestOverlapController.TARGET_SECOND ), responseSecond.getRedirects( ),
                "the second response must only hold its own redirection" );
    }

    @Test
    public void testResponseBodyGoesToTheResponseOfItsOwnRequest( ) throws Exception
    {
        RecordingResponse responseFirst = new RecordingResponse( );
        RecordingResponse responseSecond = new RecordingResponse( );
        _bean.setHook( secondRequest( _bean, TestOverlapController.VIEW_JSON, responseSecond ) );

        assertNull( _bean.processController( newRequest( TestOverlapController.VIEW_OVERLAP_JSON ), responseFirst ) );

        assertEquals( TestOverlapController.BODY_FIRST, responseFirst.getContentAsString( ),
                "the body of the first request must be written on its own response" );
        assertEquals( TestOverlapController.BODY_SECOND, responseSecond.getContentAsString( ),
                "the second response must only hold its own body" );
    }
}
