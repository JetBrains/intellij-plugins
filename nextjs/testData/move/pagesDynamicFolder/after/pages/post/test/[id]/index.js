import Link from 'next/link'

export default function Post() {
  return (
    <Link href="/post/test/[id]/[comment]">First comment</Link>
  )
}
