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
 *"
 * License 1.0
 */
package fr.paris.lutece.plugins.mylutece.modules.users.service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The descriptor and the installation script give each right of the module the same level : a right registered from
 * the descriptor (module installed from the back office) and a right installed by Liquibase are assigned alike. The
 * level 2 of MYLUTECE_USERS_MANAGEMENT is more permissive than the former level 0 of the descriptor : no upgrade script
 * changes the level of an existing right (LUT-36174)
 */
public class MyLuteceUsersRightsLevelTest extends LuteceTestCase
{
    private static final String DESCRIPTOR = "webapp/WEB-INF/plugins/mylutece-users.xml";
    private static final String INIT_SCRIPT = "src/sql/plugins/mylutece/modules/users/core/init_core_mylutece-users.sql";
    private static final String SQL_DIRECTORY = "src/sql";

    /**
     * The descriptor, the installation script and the installed right have the same level
     */
    @Test
    public void testDescriptorAndInstallationScriptGiveTheSameLevel( ) throws Exception
    {
        String strInitScript = new String( Files.readAllBytes( Paths.get( INIT_SCRIPT ) ), StandardCharsets.UTF_8 );

        for ( Map.Entry<String, Integer> entry : readDescriptorLevels( ).entrySet( ) )
        {
            Matcher matcher = Pattern.compile( "\\('" + Pattern.quote( entry.getKey( ) ) + "'\\s*,\\s*'[^']*'\\s*,\\s*(\\d+)\\s*," ).matcher( strInitScript );
            assertTrue( "right " + entry.getKey( ) + " in " + INIT_SCRIPT, matcher.find( ) );
            assertEquals( entry.getValue( ).intValue( ), Integer.parseInt( matcher.group( 1 ) ), "level of the right " + entry.getKey( ) + " in " + INIT_SCRIPT );
            assertEquals( entry.getValue( ).intValue( ), RightHome.findByPrimaryKey( entry.getKey( ) ).getLevel( ), "installed level of the right " + entry.getKey( ) );
        }
    }

    /**
     * Only the installation script sets the level of a right : an upgrade script may only make a right stricter, and the
     * level kept here is the more permissive one, so the sites keep the level they have
     */
    @Test
    public void testNoUpgradeScriptChangesTheLevelOfARight( ) throws IOException
    {
        List<Path> listScripts;
        try ( Stream<Path> paths = Files.walk( Paths.get( SQL_DIRECTORY ) ) )
        {
            listScripts = paths.filter( p -> p.toString( ).endsWith( ".sql" ) && !p.equals( Paths.get( INIT_SCRIPT ) ) ).collect( Collectors.toList( ) );
        }
        assertFalse( "SQL scripts", listScripts.isEmpty( ) );

        for ( Path script : listScripts )
        {
            String strScript = new String( Files.readAllBytes( script ), StandardCharsets.UTF_8 ).toLowerCase( );
            assertFalse( "level of a right changed by " + script, strScript.matches( "(?s).*update\\s+core_admin_right\\s+set[^;]*level_right.*" ) );
        }
    }

    private static Map<String, Integer> readDescriptorLevels( ) throws Exception
    {
        Map<String, Integer> mapLevels = new LinkedHashMap<>( );
        NodeList features = DocumentBuilderFactory.newInstance( ).newDocumentBuilder( ).parse( new File( DESCRIPTOR ) )
                .getElementsByTagName( "admin-feature" );

        for ( int i = 0; i < features.getLength( ); i++ )
        {
            Element feature = (Element) features.item( i );
            mapLevels.put( feature.getElementsByTagName( "feature-id" ).item( 0 ).getTextContent( ).trim( ),
                    Integer.valueOf( feature.getElementsByTagName( "feature-level" ).item( 0 ).getTextContent( ).trim( ) ) );
        }
        assertFalse( "rights of the descriptor", mapLevels.isEmpty( ) );

        return mapLevels;
    }
}
