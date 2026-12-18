/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 * License 1.0
 */
package fr.paris.lutece.portal.util.mvc.admin;

import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.util.mvc.commons.annotations.ResponseBody;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 * A controller used by {@link MvcOverlappingRequestsTest}: its views run a hook (the second request, run to its end on the same bean
 * instance) after the controller was entered and before they write the response, like two overlapping requests of one admin session.
 */
@RequestScoped
@Named
@Controller( controllerJsp = TestOverlapController.CONTROLLER_JSP, controllerPath = TestOverlapController.CONTROLLER_PATH, right = TestOverlapController.RIGHT, securityTokenEnabled = false )
public class TestOverlapController extends MVCAdminJspBean
{
    private static final long serialVersionUID = 1L;

    public static final String CONTROLLER_JSP = "TestMvcOverlap.jsp";
    public static final String CONTROLLER_PATH = "jsp/admin/";
    /** An admin right declared by the core init scripts, so {@code init} finds it. */
    public static final String RIGHT = "CORE_PORTLET_TEMPLATE_MANAGEMENT";

    public static final String VIEW_OVERLAP_REDIRECT = "overlapredirect";
    public static final String VIEW_OVERLAP_JSON = "overlapjson";
    public static final String VIEW_REDIRECT = "redirect";
    public static final String VIEW_JSON = "json";

    public static final String TARGET_FIRST = "View.jsp?view=first";
    public static final String TARGET_SECOND = "View.jsp?view=second";
    public static final String BODY_FIRST = "BODY-FIRST";
    public static final String BODY_SECOND = "BODY-SECOND";

    private transient Runnable _hook;

    /**
     * @param hook
     *            what runs inside the overlapping views, before they write the response
     */
    public void setHook( Runnable hook )
    {
        _hook = hook;
    }

    private void runHook( )
    {
        Runnable hook = _hook;
        _hook = null;

        if ( hook != null )
        {
            hook.run( );
        }
    }

    @View( value = VIEW_OVERLAP_REDIRECT, defaultView = true )
    public String overlapRedirect( HttpServletRequest request )
    {
        runHook( );
        return redirect( request, TARGET_FIRST );
    }

    @View( VIEW_REDIRECT )
    public String redirectSecond( HttpServletRequest request )
    {
        return redirect( request, TARGET_SECOND );
    }

    @View( VIEW_OVERLAP_JSON )
    @ResponseBody
    public String overlapJson( )
    {
        runHook( );
        return BODY_FIRST;
    }

    @View( VIEW_JSON )
    @ResponseBody
    public String jsonSecond( )
    {
        return BODY_SECOND;
    }
}
