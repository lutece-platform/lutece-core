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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.test.mocks.MockServletConfig;
import jakarta.inject.Inject;

/**
 * AdminJspBeanTest Test Class
 *
 */
public class AdminJspBeanTest extends LuteceTestCase
{
    private static final String PARAMETER_PAGE_ID = "page_id"; // home page
    private static final String TEST_PAGE_ID = "1"; // home page
    private static final String ATTRIBUTE_ADMIN_USER = "lutece_admin_user";
    @Inject
    private AdminPageJspBean _instance;

    /**
     * Test of getAdminPage method, of class fr.paris.lutece.portal.web.admin.AdminJspBean.
     */
    @Test
    public void testGetAdminPage() throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter(PARAMETER_PAGE_ID, TEST_PAGE_ID);
        // the site administration shows a page to a user who may view it (shipped role all_site_manager: VIEW on all the pages)
        AdminUser user = new AdminUser();
        java.util.Map<String, fr.paris.lutece.portal.business.rbac.RBACRole> roles = new java.util.HashMap<>();
        roles.put("all_site_manager", fr.paris.lutece.portal.business.rbac.RBACRoleHome.findByPrimaryKey("all_site_manager"));
        user.setRoles(roles);
        AdminUserUtils.registerAdminUserWithRight(request, user, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE);

        _instance.init(request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE);

        assertTrue(StringUtils.isNotEmpty(_instance.getAdminPage(request)));
    }

    /**
     * Test of getAdminPagePreview method, of class fr.paris.lutece.portal.web.admin.AdminJspBean.
     * 
     * @throws UserNotSignedException
     */
    @Test
    public void testGetAdminPagePreview() throws AccessDeniedException, UserNotSignedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest();

        // FIXME : MokeHttpServletRequest should be fixed to support attributes
        Map<String, Right> mapRights = new HashMap<>();
        Right right = new Right();
        right.setId(AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE);
        mapRights.put(AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE, right);
        AdminUser user = new AdminUser();
        user.setRights(mapRights);
        user.setLocale(new Locale("fr", "FR", ""));
        request.getSession(true).setAttribute(ATTRIBUTE_ADMIN_USER, user);
        LocalVariables.setLocal(new MockServletConfig(), request, new MockHttpServletResponse());

        _instance.init(request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE);

        try
        {
            _instance.getAdminPagePreview(request);
        } catch (SiteMessageException e)
        {
            fail();
        }
    }

    @AfterEach
    public void tearDown() throws Exception
    {
        LocalVariables.setLocal(null, null, null);
    }
}
