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
package fr.paris.lutece.portal.service.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;

/**
 * Resources excluded from the token validation when a *.securityTokenFilterAdmin.exclude property is empty (LUT-36318): it excludes nothing and
 * does not make the initialization of the filter fail
 */
public class SecurityTokenFilterAdminExcludedResourcesTest
{
    @Test
    public void testEmptyAndBlankValues( )
    {
        Set<String> excluded = SecurityTokenFilterAdmin.getExcludedResources( new SmallRyeConfigBuilder( )
                .withSources( new PropertiesConfigSource( Map.of( "empty.securityTokenFilterAdmin.exclude", "", "blank.securityTokenFilterAdmin.exclude",
                        " ", "myplugin.securityTokenFilterAdmin.exclude", "jsp/admin/plugins/myplugin/A.jsp, jsp/admin/plugins/myplugin/B.jsp",
                        "other.property", "x" ), "lut36318", 500 ) )
                .build( ) );

        assertEquals( Set.of( "jsp/admin/plugins/myplugin/A.jsp", "jsp/admin/plugins/myplugin/B.jsp" ), excluded );
    }
}
