/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.securityheader;

import java.util.List;
import java.util.Map;

/**
 * Declares the Content-Security-Policy sources a plugin needs: the hosts it loads its map tiles, scripts, fonts or media from.
 * <p>
 * The implementations are CDI beans, discovered by the core. Their sources are added at run time to the
 * <code>Content-Security-Policy</code> and <code>Content-Security-Policy-Report-Only</code> headers managed in the back office,
 * without changing the values the administrator stored. They are used only when the plugin is installed and enabled and the
 * administrator did not refuse them.
 * </p>
 * <p>
 * Only fetch directives are accepted (<code>img-src</code>, <code>connect-src</code>, <code>media-src</code>, <code>font-src</code>,
 * <code>style-src</code>, <code>script-src</code>, <code>frame-src</code>, <code>worker-src</code>), with host sources
 * (<code>https://tile.openstreetmap.org</code>, <code>https://*.example.org</code>). <code>data:</code> and <code>blob:</code> are
 * accepted for <code>img-src</code>, <code>media-src</code> and <code>font-src</code> only. <code>*</code>, a scheme alone,
 * <code>'unsafe-inline'</code>, <code>'unsafe-eval'</code> and any value holding <code>;</code>, <code>,</code> or a white space are
 * refused and logged as errors.
 * </p>
 *
 * <pre>
 * &#64;ApplicationScoped
 * public class MyPluginContentSecurityPolicySourceProvider implements IContentSecurityPolicySourceProvider
 * {
 *     public String getPluginName( )
 *     {
 *         return "myplugin";
 *     }
 *
 *     public Map&lt;String, List&lt;String&gt;&gt; getSources( )
 *     {
 *         return Map.of( "img-src", List.of( "https://tile.openstreetmap.org" ) );
 *     }
 * }
 * </pre>
 */
public interface IContentSecurityPolicySourceProvider
{
    /**
     * Returns the name of the plugin that needs the sources. The sources are used only while this plugin is installed and enabled.
     *
     * @return the plugin name
     */
    String getPluginName( );

    /**
     * Returns the sources the plugin needs, by directive.
     *
     * @return the sources, keyed by directive name (for instance <code>img-src</code>)
     */
    Map<String, List<String>> getSources( );
}
