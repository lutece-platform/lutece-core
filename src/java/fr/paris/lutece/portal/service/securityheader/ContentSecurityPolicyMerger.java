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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Validates the Content-Security-Policy sources declared by the plugins and merges them into a policy. Pure functions: no state, no
 * logging, the warnings are returned to the caller.
 */
public final class ContentSecurityPolicyMerger
{
    /** Name of the Content-Security-Policy header */
    public static final String HEADER_CSP = "Content-Security-Policy";
    /** Name of the Content-Security-Policy-Report-Only header */
    public static final String HEADER_CSP_REPORT_ONLY = "Content-Security-Policy-Report-Only";

    private static final String DEFAULT_SRC = "default-src";
    private static final String CHILD_SRC = "child-src";
    private static final String SCRIPT_SRC = "script-src";
    private static final String NONE = "'none'";
    private static final String DIRECTIVE_SEPARATOR = ";";
    private static final String POLICY_SEPARATOR = ",";

    /** The fetch directives a plugin may add sources to, with their CSP3 fallback chain */
    private static final Map<String, List<String>> FALLBACKS = new LinkedHashMap<>( );
    /** The directives that accept data: and blob: from a plugin */
    private static final Set<String> SCHEME_SOURCE_DIRECTIVES = Set.of( "img-src", "media-src", "font-src" );
    private static final Set<String> SCHEME_SOURCES = Set.of( "data:", "blob:" );
    private static final Pattern PATTERN_SCHEME_ALONE = Pattern.compile( "^[a-z][a-z0-9+.-]*:$", Pattern.CASE_INSENSITIVE );
    // [scheme://][*.]host[:port|:*][/path] : a host source of CSP3, the host being a name (never * alone)
    private static final Pattern PATTERN_HOST_SOURCE = Pattern.compile(
            "^(?:[a-z][a-z0-9+.-]*://)?(?:\\*\\.)?[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*(?::(?:[0-9]{1,5}|\\*))?(?:/[^\\s;,']*)?$",
            Pattern.CASE_INSENSITIVE );
    private static final Pattern PATTERN_WHITE_SPACE = Pattern.compile( "\\s" );

    static
    {
        FALLBACKS.put( "img-src", List.of( DEFAULT_SRC ) );
        FALLBACKS.put( "connect-src", List.of( DEFAULT_SRC ) );
        FALLBACKS.put( "media-src", List.of( DEFAULT_SRC ) );
        FALLBACKS.put( "font-src", List.of( DEFAULT_SRC ) );
        FALLBACKS.put( "style-src", List.of( DEFAULT_SRC ) );
        FALLBACKS.put( SCRIPT_SRC, List.of( DEFAULT_SRC ) );
        FALLBACKS.put( "frame-src", List.of( CHILD_SRC, DEFAULT_SRC ) );
        FALLBACKS.put( "worker-src", List.of( CHILD_SRC, SCRIPT_SRC, DEFAULT_SRC ) );
    }

    /**
     * Private constructor
     */
    private ContentSecurityPolicyMerger( )
    {
    }

    /**
     * Tells whether a header is a Content-Security-Policy (enforced or report only)
     *
     * @param strHeaderName
     *            the header name
     * @return true for Content-Security-Policy and Content-Security-Policy-Report-Only
     */
    public static boolean isContentSecurityPolicy( String strHeaderName )
    {
        return HEADER_CSP.equalsIgnoreCase( strHeaderName ) || HEADER_CSP_REPORT_ONLY.equalsIgnoreCase( strHeaderName );
    }

    /**
     * Returns the directives a plugin may add sources to
     *
     * @return the directive names
     */
    public static Set<String> getAllowedDirectives( )
    {
        return Collections.unmodifiableSet( FALLBACKS.keySet( ) );
    }

    /**
     * Normalizes a directive name
     *
     * @param strDirective
     *            the directive name
     * @return the name trimmed and in lower case, null for null
     */
    public static String normalizeDirective( String strDirective )
    {
        return ( strDirective == null ) ? null : strDirective.trim( ).toLowerCase( Locale.ROOT );
    }

    /**
     * Checks a source declared by a plugin
     *
     * @param strDirective
     *            the directive
     * @param strSource
     *            the source
     * @return null when the source is accepted, the reason of the refusal otherwise
     */
    public static String validate( String strDirective, String strSource )
    {
        String strName = normalizeDirective( strDirective );
        if ( strName == null || strName.isEmpty( ) )
        {
            return "empty directive";
        }
        if ( !FALLBACKS.containsKey( strName ) )
        {
            return "directive " + strName + " is not one of the fetch directives a plugin may extend " + FALLBACKS.keySet( );
        }
        if ( strSource == null || strSource.isEmpty( ) )
        {
            return "empty source";
        }
        if ( strSource.contains( DIRECTIVE_SEPARATOR ) || strSource.contains( POLICY_SEPARATOR ) || PATTERN_WHITE_SPACE.matcher( strSource ).find( ) )
        {
            return "a source cannot hold ';', ',' or a white space";
        }
        String strLower = strSource.toLowerCase( Locale.ROOT );
        if ( SCHEME_SOURCES.contains( strLower ) )
        {
            return SCHEME_SOURCE_DIRECTIVES.contains( strName ) ? null : strLower + " is accepted for " + SCHEME_SOURCE_DIRECTIVES + " only";
        }
        if ( "*".equals( strLower ) )
        {
            return "the wildcard * is refused";
        }
        if ( "'unsafe-inline'".equals( strLower ) || "'unsafe-eval'".equals( strLower ) )
        {
            return strLower + " is refused";
        }
        if ( PATTERN_SCHEME_ALONE.matcher( strLower ).matches( ) )
        {
            return "a scheme alone is refused";
        }
        if ( !PATTERN_HOST_SOURCE.matcher( strSource ).matches( ) )
        {
            return "only host sources are accepted";
        }
        return null;
    }

    /**
     * Keeps the sources of the plugins that are enabled and not refused by the administrator
     *
     * @param listSources
     *            the declared sources
     * @param isPluginEnabled
     *            tells whether a plugin is installed and enabled
     * @param isRefused
     *            tells whether the administrator refused the sources of a plugin
     * @return the sources to merge
     */
    public static List<ContentSecurityPolicySource> filterActive( List<ContentSecurityPolicySource> listSources, Predicate<String> isPluginEnabled,
            Predicate<String> isRefused )
    {
        List<ContentSecurityPolicySource> listActive = new ArrayList<>( );
        for ( ContentSecurityPolicySource source : listSources )
        {
            if ( isPluginEnabled.test( source.getPluginName( ) ) && !isRefused.test( source.getPluginName( ) ) )
            {
                listActive.add( source );
            }
        }
        return listActive;
    }

    /**
     * Merges sources into a policy. A directive present receives the sources it lacks; a directive absent is created from its CSP3
     * fallback (default-src, child-src, script-src) and the source, so that the other sources of the fallback stay allowed; without
     * fallback nothing is added, everything being allowed already. A directive (or its fallback) that is 'none' and a value holding
     * several policies separated by a comma are left as they are, with a warning.
     *
     * @param strPolicy
     *            the policy stored by the administrator
     * @param listSources
     *            the sources to merge, already validated
     * @return the effective policy and the warnings
     */
    public static MergeResult merge( String strPolicy, List<ContentSecurityPolicySource> listSources )
    {
        List<String> listWarnings = new ArrayList<>( );
        if ( strPolicy == null || strPolicy.isBlank( ) || listSources == null || listSources.isEmpty( ) )
        {
            return new MergeResult( strPolicy, listWarnings );
        }
        if ( strPolicy.contains( POLICY_SEPARATOR ) )
        {
            listWarnings.add( "the value holds several policies separated by a comma: the sources of the plugins are not added" );
            return new MergeResult( strPolicy, listWarnings );
        }

        List<Directive> listDirectives = new ArrayList<>( );
        Map<String, Directive> mapDirectives = new LinkedHashMap<>( );
        for ( String strPart : strPolicy.split( DIRECTIVE_SEPARATOR ) )
        {
            String strTrimmed = strPart.trim( );
            if ( !strTrimmed.isEmpty( ) )
            {
                String [ ] tokens = strTrimmed.split( "\\s+" );
                Directive directive = new Directive( tokens [0] );
                for ( int i = 1; i < tokens.length; i++ )
                {
                    directive._listValues.add( tokens [i] );
                }
                listDirectives.add( directive );
                // A repeated directive is ignored by the browsers: the first one counts
                mapDirectives.putIfAbsent( normalizeDirective( tokens [0] ), directive );
            }
        }

        boolean bChanged = false;
        for ( ContentSecurityPolicySource source : listSources )
        {
            Directive directive = mapDirectives.get( source.getDirective( ) );
            if ( directive != null )
            {
                if ( directive.contains( NONE ) )
                {
                    listWarnings.add( source.getDirective( ) + " is 'none': " + source + " not added" );
                }
                else if ( !directive.contains( source.getSource( ) ) )
                {
                    directive._listValues.add( source.getSource( ) );
                    bChanged = true;
                }
                continue;
            }

            Directive fallback = getFallback( mapDirectives, source.getDirective( ) );
            if ( fallback == null )
            {
                // Neither the directive nor a fallback: the policy does not restrict this kind of resource
                continue;
            }
            if ( fallback.contains( NONE ) )
            {
                listWarnings.add( source.getDirective( ) + " falls back to " + fallback._strName + " which is 'none': " + source + " not added" );
            }
            else if ( !fallback.contains( source.getSource( ) ) )
            {
                Directive created = new Directive( source.getDirective( ) );
                created._listValues.addAll( fallback._listValues );
                created._listValues.add( source.getSource( ) );
                listDirectives.add( created );
                mapDirectives.put( source.getDirective( ), created );
                bChanged = true;
            }
        }

        if ( !bChanged )
        {
            return new MergeResult( strPolicy, listWarnings );
        }

        StringBuilder sbPolicy = new StringBuilder( );
        for ( Directive directive : listDirectives )
        {
            if ( sbPolicy.length( ) > 0 )
            {
                sbPolicy.append( "; " );
            }
            sbPolicy.append( directive._strName );
            for ( String strValue : directive._listValues )
            {
                sbPolicy.append( ' ' ).append( strValue );
            }
        }
        return new MergeResult( sbPolicy.toString( ), listWarnings );
    }

    /**
     * Returns the first directive of the fallback chain present in the policy
     *
     * @param mapDirectives
     *            the directives of the policy
     * @param strDirective
     *            the directive absent from the policy
     * @return the fallback directive, null when none is present
     */
    private static Directive getFallback( Map<String, Directive> mapDirectives, String strDirective )
    {
        for ( String strFallback : FALLBACKS.getOrDefault( strDirective, List.of( ) ) )
        {
            Directive fallback = mapDirectives.get( strFallback );
            if ( fallback != null )
            {
                return fallback;
            }
        }
        return null;
    }

    /**
     * A directive of a policy: its name as written and its values
     */
    private static final class Directive
    {
        private final String _strName;
        private final List<String> _listValues = new ArrayList<>( );

        Directive( String strName )
        {
            _strName = strName;
        }

        boolean contains( String strValue )
        {
            return _listValues.stream( ).anyMatch( strValue::equalsIgnoreCase );
        }
    }

    /**
     * The result of a merge: the effective policy and the warnings to log
     */
    public static final class MergeResult
    {
        private final String _strPolicy;
        private final List<String> _listWarnings;

        MergeResult( String strPolicy, List<String> listWarnings )
        {
            _strPolicy = strPolicy;
            _listWarnings = Collections.unmodifiableList( listWarnings );
        }

        /**
         * @return the effective policy
         */
        public String getPolicy( )
        {
            return _strPolicy;
        }

        /**
         * @return the warnings
         */
        public List<String> getWarnings( )
        {
            return _listWarnings;
        }
    }
}
