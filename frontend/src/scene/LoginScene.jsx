import React, { useRef } from 'react';
import { Canvas, useFrame } from '@react-three/fiber';
import { RoundedBox } from '@react-three/drei';

function AmbientParcelAndCard() {
  const groupRef = useRef();
  const cardRef = useRef();

  useFrame((state) => {
    const t = state.clock.elapsedTime;
    if (groupRef.current) {
      groupRef.current.rotation.y = Math.sin(t * 0.22) * 0.35 + 0.3;
      groupRef.current.position.y = Math.sin(t * 0.55) * 0.1;
    }
    if (cardRef.current) {
      cardRef.current.position.y = 0.65 + Math.cos(t * 0.7) * 0.08;
      cardRef.current.rotation.z = Math.sin(t * 0.35) * 0.06;
    }
  });

  return (
    <>
      <color attach="background" args={['#0E1726']} />
      <ambientLight intensity={0.45} color="#E6EAF2" />
      <directionalLight position={[4, 5, 4]} intensity={1.8} color="#FFF3DC" />
      <directionalLight position={[-4, -2, -2]} intensity={0.4} color="#7A94BC" />

      <group ref={groupRef} position={[-1.8, -0.35, -1.2]}>
        <RoundedBox args={[1.5, 1.0, 1.1]} radius={0.08} smoothness={3}>
          <meshStandardMaterial color="#1B2942" roughness={0.55} metalness={0.22} />
        </RoundedBox>
        <RoundedBox args={[1.52, 1.02, 0.18]} radius={0.02}>
          <meshStandardMaterial color="#B59F6B" roughness={0.4} metalness={0.35} />
        </RoundedBox>
      </group>

      <group ref={cardRef} position={[2.2, 0.65, -2.0]} rotation={[-0.15, -0.45, 0]}>
        <RoundedBox args={[1.7, 1.04, 0.06]} radius={0.05}>
          <meshStandardMaterial color="#243450" roughness={0.38} metalness={0.25} />
        </RoundedBox>
        <RoundedBox args={[0.32, 0.24, 0.072]} radius={0.02} position={[-0.5, 0.06, 0]}>
          <meshStandardMaterial color="#B59F6B" roughness={0.32} metalness={0.6} />
        </RoundedBox>
      </group>
    </>
  );
}

export default function LoginScene() {
  return (
    <Canvas
      dpr={[1, 1.5]}
      camera={{ position: [0, 0.4, 5.8], fov: 40 }}
      gl={{ antialias: true, powerPreference: 'low-power' }}
      style={{ width: '100%', height: '100%' }}
    >
      <AmbientParcelAndCard />
    </Canvas>
  );
}
